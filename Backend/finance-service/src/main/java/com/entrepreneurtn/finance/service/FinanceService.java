package com.entrepreneurtn.finance.service;

import com.entrepreneurtn.finance.domain.CapitalContribution;
import com.entrepreneurtn.finance.domain.ContributionRepository;
import com.entrepreneurtn.finance.domain.FinancialTransaction;
import com.entrepreneurtn.finance.domain.Invoice;
import com.entrepreneurtn.finance.domain.InvoiceRepository;
import com.entrepreneurtn.finance.domain.ProcessedEvent;
import com.entrepreneurtn.finance.domain.ProcessedEventRepository;
import com.entrepreneurtn.finance.domain.TransactionRepository;
import com.entrepreneurtn.finance.messaging.DomainEvent;
import com.entrepreneurtn.finance.messaging.InvoiceSent;
import com.entrepreneurtn.finance.web.Dtos.CapitalResponse;
import com.entrepreneurtn.finance.web.Dtos.ContributionRequest;
import com.entrepreneurtn.finance.web.Dtos.ContributionResponse;
import com.entrepreneurtn.finance.web.Dtos.InvoiceLineDto;
import com.entrepreneurtn.finance.web.Dtos.InvoiceRequest;
import com.entrepreneurtn.finance.web.Dtos.SummaryResponse;
import com.entrepreneurtn.finance.web.Dtos.TransactionRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

/**
 * Regle d'acces : chaque ligne (facture, transaction, apport) appartient a l'utilisateur du JWT (ownerId = sub).
 * Un utilisateur ne voit que les siennes ; un ADMIN voit tout. Le bilan (summary) suit la meme regle : quand
 * roadmap-service appelle /summary avec le token de l'utilisateur, il obtient le bilan de cet utilisateur.
 */
@Service
public class FinanceService {

    private static final Logger log = LoggerFactory.getLogger(FinanceService.class);

    private final InvoiceRepository invoices;
    private final TransactionRepository transactions;
    private final ContributionRepository contributions;
    private final ProcessedEventRepository processed;
    private final ApplicationEventPublisher events;

    public FinanceService(InvoiceRepository invoices, TransactionRepository transactions,
                          ContributionRepository contributions, ProcessedEventRepository processed,
                          ApplicationEventPublisher events) {
        this.invoices = invoices;
        this.transactions = transactions;
        this.contributions = contributions;
        this.processed = processed;
        this.events = events;
    }

    // ---------------------------------------------------------------- factures

    @Transactional
    public Invoice createInvoice(Caller caller, InvoiceRequest request) {
        if (request.dueDate() != null && request.dueDate().isBefore(request.issueDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "dueDate ne peut pas précéder issueDate");
        }
        Invoice invoice = new Invoice(request.projectId(), caller.id(), request.clientName(), request.issueDate(),
                request.dueDate(), request.lines().stream().map(InvoiceLineDto::toEntity).toList());
        invoice = invoices.save(invoice);
        invoice.assignNumber(); // le numero contient l'id, connu apres l'insertion
        return invoice;
    }

    @Transactional(readOnly = true)
    public Invoice getInvoice(Caller caller, Long id) {
        return accessibleInvoice(caller, id);
    }

    @Transactional(readOnly = true)
    public List<Invoice> invoicesOfProject(Caller caller, Long projectId, Invoice.Status status) {
        return invoices.search(projectId, scope(caller), status);
    }

    /**
     * Change le statut selon les transitions autorisees (409 sinon). Le passage a SENT declenche l'evenement
     * InvoiceIssued, publie une fois la transaction validee.
     */
    @Transactional
    public Invoice updateInvoiceStatus(Caller caller, Long id, Invoice.Status target) {
        Invoice invoice = accessibleInvoice(caller, id);
        if (!invoice.getStatus().canGoTo(target)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Transition interdite : " + invoice.getStatus() + " -> " + target);
        }
        invoice.setStatus(target);
        if (target == Invoice.Status.SENT) {
            events.publishEvent(new InvoiceSent(invoice.getProjectId(), invoice.getId(), Instant.now()));
        }
        return invoice;
    }

    // ---------------------------------------------------------------- transactions et bilan

    @Transactional
    public FinancialTransaction createTransaction(Caller caller, TransactionRequest r) {
        return transactions.save(new FinancialTransaction(r.projectId(), caller.id(), r.type(), r.category(),
                r.amount(), r.date(), r.description()));
    }

    @Transactional(readOnly = true)
    public List<FinancialTransaction> transactionsOfProject(Caller caller, Long projectId, LocalDate from, LocalDate to) {
        if (from != null && to != null && to.isBefore(from)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "to ne peut pas précéder from");
        }
        return transactions.search(projectId, scope(caller), from, to);
    }

    @Transactional(readOnly = true)
    public SummaryResponse summary(Caller caller, Long projectId) {
        BigDecimal income = transactions.sum(projectId, scope(caller), FinancialTransaction.Type.INCOME);
        BigDecimal expense = transactions.sum(projectId, scope(caller), FinancialTransaction.Type.EXPENSE);
        return new SummaryResponse(income, expense, income.subtract(expense));
    }

    // ---------------------------------------------------------------- capital

    @Transactional
    public CapitalContribution addContribution(Caller caller, ContributionRequest r) {
        return contributions.save(new CapitalContribution(r.projectId(), caller.id(), r.contributorName(), r.amount(),
                r.contributionDate(), r.kind()));
    }

    @Transactional(readOnly = true)
    public CapitalResponse capital(Caller caller, Long projectId) {
        List<CapitalContribution> list = contributions.search(projectId, scope(caller));
        BigDecimal total = list.stream().map(CapitalContribution::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new CapitalResponse(projectId, total, list.stream().map(ContributionResponse::of).toList());
    }

    // ---------------------------------------------------------------- evenements (asynchrone)

    /**
     * OrderConfirmed (supplier-service) : enregistre une depense EXPENSE pour le projet.
     * Idempotent (identifiant d'evenement memorise) ; un message mal forme est ignore et journalise, jamais relance.
     * L'evenement ne porte pas le proprietaire : on utilise data.ownerId s'il est fourni, sinon le proprietaire deja
     * connu du projet dans cette base, sinon aucun (la depense n'est alors visible que des ADMIN).
     */
    @Transactional
    public void handleEvent(DomainEvent event) {
        if (event.id() == null || event.data() == null || event.type() == null) {
            log.warn("Événement ignoré (id, type ou data absent) : {}", event);
            return;
        }
        if (processed.existsById(event.id())) {
            log.info("Événement {} déjà traité : ignoré", event.id());
            return;
        }
        if (event.type().equals("OrderConfirmed")) {
            onOrderConfirmed(event);
        } else {
            log.info("Type d'événement non géré par finance-service : {}", event.type());
        }
        processed.save(new ProcessedEvent(event.id()));
    }

    private void onOrderConfirmed(DomainEvent event) {
        Long projectId = asLong(event.data().get("projectId"));
        BigDecimal amount = asDecimal(event.data().get("totalAmount"));
        if (projectId == null || amount == null || amount.signum() <= 0) {
            log.warn("OrderConfirmed ignoré (projectId ou totalAmount invalide) : {}", event.data());
            return;
        }
        Object orderId = event.data().get("orderId");
        String owner = event.data().get("ownerId") instanceof String s && !s.isBlank() ? s : knownOwner(projectId);
        transactions.save(new FinancialTransaction(projectId, owner, FinancialTransaction.Type.EXPENSE, "ACHATS",
                amount, dateOf(event.data().get("confirmedAt")), "Commande fournisseur " + orderId));
    }

    private String knownOwner(Long projectId) {
        return contributions.ownersOf(projectId).stream().findFirst()
                .orElseGet(() -> transactions.ownersOf(projectId).stream().findFirst().orElse(null));
    }

    private static LocalDate dateOf(Object value) {
        if (value instanceof String s) {
            try {
                return Instant.parse(s).atZone(ZoneOffset.UTC).toLocalDate();
            } catch (RuntimeException ignored) {
                try {
                    return LocalDate.parse(s);
                } catch (RuntimeException ignoredToo) {
                    // date illisible : on retombe sur aujourd'hui
                }
            }
        }
        return LocalDate.now(ZoneOffset.UTC);
    }

    private static Long asLong(Object value) {
        if (value instanceof Number n) {
            return n.longValue();
        }
        if (value instanceof String s) {
            try {
                return Long.valueOf(s.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private static BigDecimal asDecimal(Object value) {
        try {
            if (value instanceof Number || value instanceof String) {
                return new BigDecimal(value.toString().trim()).setScale(3, java.math.RoundingMode.HALF_UP);
            }
        } catch (NumberFormatException ignored) {
            // montant illisible
        }
        return null;
    }

    // ---------------------------------------------------------------- acces

    /** null = pas de filtre (ADMIN) ; sinon l'identifiant Keycloak de l'appelant. */
    private static String scope(Caller caller) {
        return caller.admin() ? null : caller.id();
    }

    /** 404 si la facture n'existe pas, 403 si elle appartient a un autre utilisateur (sauf ADMIN). */
    private Invoice accessibleInvoice(Caller caller, Long id) {
        Invoice invoice = invoices.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Facture " + id + " introuvable"));
        if (!caller.admin() && !invoice.getOwnerId().equals(caller.id())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cette facture ne vous appartient pas");
        }
        return invoice;
    }
}

package com.entrepreneurtn.finance.web;

import com.entrepreneurtn.finance.domain.CapitalContribution;
import com.entrepreneurtn.finance.domain.FinancialTransaction;
import com.entrepreneurtn.finance.domain.Invoice;
import com.entrepreneurtn.finance.service.Caller;
import com.entrepreneurtn.finance.service.FinanceService;
import com.entrepreneurtn.finance.web.Dtos.CapitalResponse;
import com.entrepreneurtn.finance.web.Dtos.ContributionRequest;
import com.entrepreneurtn.finance.web.Dtos.ContributionResponse;
import com.entrepreneurtn.finance.web.Dtos.InvoiceRequest;
import com.entrepreneurtn.finance.web.Dtos.InvoiceResponse;
import com.entrepreneurtn.finance.web.Dtos.InvoiceStatusUpdate;
import com.entrepreneurtn.finance.web.Dtos.SummaryResponse;
import com.entrepreneurtn.finance.web.Dtos.TransactionRequest;
import com.entrepreneurtn.finance.web.Dtos.TransactionResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api")
public class FinanceController {

    private final FinanceService service;

    public FinanceController(FinanceService service) {
        this.service = service;
    }

    // ------------------------------------------------------------ factures

    @Tag(name = "invoices")
    @Operation(summary = "Créer une facture (statut DRAFT, total calculé)")
    @PostMapping("/invoices")
    public ResponseEntity<InvoiceResponse> createInvoice(@Valid @RequestBody InvoiceRequest request, Authentication auth) {
        Invoice invoice = service.createInvoice(Caller.from(auth), request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(invoice.getId()).toUri();
        return ResponseEntity.created(location).body(InvoiceResponse.of(invoice));
    }

    @Tag(name = "invoices")
    @Operation(summary = "Consulter une facture")
    @GetMapping("/invoices/{id}")
    public InvoiceResponse getInvoice(@PathVariable Long id, Authentication auth) {
        return InvoiceResponse.of(service.getInvoice(Caller.from(auth), id));
    }

    @Tag(name = "invoices")
    @Operation(summary = "Factures d'un projet, filtrables par statut (DRAFT, SENT, PAID, OVERDUE, CANCELLED)")
    @GetMapping("/projects/{id}/invoices")
    public List<InvoiceResponse> invoicesOfProject(@PathVariable Long id,
                                                   @RequestParam(required = false) Invoice.Status status,
                                                   Authentication auth) {
        return service.invoicesOfProject(Caller.from(auth), id, status).stream().map(InvoiceResponse::of).toList();
    }

    @Tag(name = "invoices")
    @Operation(summary = "Changer le statut d'une facture (SENT publie l'événement InvoiceIssued)")
    @PatchMapping("/invoices/{id}/status")
    public InvoiceResponse updateStatus(@PathVariable Long id, @Valid @RequestBody InvoiceStatusUpdate body,
                                        Authentication auth) {
        return InvoiceResponse.of(service.updateInvoiceStatus(Caller.from(auth), id, body.status()));
    }

    // ------------------------------------------------------------ transactions

    @Tag(name = "transactions")
    @Operation(summary = "Enregistrer un revenu (INCOME) ou une dépense (EXPENSE)")
    @PostMapping("/transactions")
    public ResponseEntity<TransactionResponse> createTransaction(@Valid @RequestBody TransactionRequest request,
                                                                 Authentication auth) {
        FinancialTransaction t = service.createTransaction(Caller.from(auth), request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(t.getId()).toUri();
        return ResponseEntity.created(location).body(TransactionResponse.of(t));
    }

    @Tag(name = "transactions")
    @Operation(summary = "Transactions d'un projet sur une période (bornes incluses, format AAAA-MM-JJ)")
    @GetMapping("/projects/{id}/transactions")
    public List<TransactionResponse> transactionsOfProject(
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            Authentication auth) {
        return service.transactionsOfProject(Caller.from(auth), id, from, to).stream().map(TransactionResponse::of).toList();
    }

    @Tag(name = "transactions")
    @Operation(summary = "Bilan d'un projet : revenus, dépenses, solde (appelé par roadmap-service, de façon synchrone)")
    @GetMapping("/projects/{id}/summary")
    public SummaryResponse summary(@PathVariable Long id, Authentication auth) {
        return service.summary(Caller.from(auth), id);
    }

    // ------------------------------------------------------------ capital

    @Tag(name = "capital")
    @Operation(summary = "Enregistrer un apport au capital (CASH ou IN_KIND)")
    @PostMapping("/capital-contributions")
    public ResponseEntity<ContributionResponse> addContribution(@Valid @RequestBody ContributionRequest request,
                                                                Authentication auth) {
        CapitalContribution c = service.addContribution(Caller.from(auth), request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(c.getId()).toUri();
        return ResponseEntity.created(location).body(ContributionResponse.of(c));
    }

    @Tag(name = "capital")
    @Operation(summary = "Capital d'un projet et liste des apports")
    @GetMapping("/projects/{id}/capital")
    public CapitalResponse capital(@PathVariable Long id, Authentication auth) {
        return service.capital(Caller.from(auth), id);
    }
}

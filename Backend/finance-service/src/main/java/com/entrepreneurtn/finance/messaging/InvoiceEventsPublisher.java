package com.entrepreneurtn.finance.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Map;

/**
 * Publie InvoiceIssued APRES la validation de la transaction (regle de l'equipe : jamais avant l'enregistrement en base).
 * Si RabbitMQ est en panne, l'erreur est journalisee : la facture reste bien SENT, la requete ne doit pas echouer.
 */
@Component
public class InvoiceEventsPublisher {

    private static final Logger log = LoggerFactory.getLogger(InvoiceEventsPublisher.class);

    private final EventPublisher publisher;

    public InvoiceEventsPublisher(EventPublisher publisher) {
        this.publisher = publisher;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onInvoiceSent(InvoiceSent sent) {
        try {
            publisher.publish(DomainEvent.of("InvoiceIssued", "finance-service", Map.of(
                    "projectId", sent.projectId(),
                    "invoiceId", sent.invoiceId(),
                    "issuedAt", sent.issuedAt().toString())));
        } catch (RuntimeException e) {
            log.error("Échec de publication de InvoiceIssued pour la facture {} : {}", sent.invoiceId(), e.getMessage());
        }
    }
}

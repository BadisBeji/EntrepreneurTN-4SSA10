package com.entrepreneurtn.finance.messaging;

import java.time.Instant;

/** Evenement interne : une facture vient de passer a SENT (la transaction n'est pas encore validee). */
public record InvoiceSent(Long projectId, Long invoiceId, Instant issuedAt) {
}

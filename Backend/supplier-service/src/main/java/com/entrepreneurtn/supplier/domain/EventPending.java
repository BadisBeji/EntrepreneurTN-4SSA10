package com.entrepreneurtn.supplier.domain;

import java.time.Instant;

/**
 * Evenement OrderConfirmed a publier, garde dans le document de la commande. eventId ne change jamais :
 * si l'evenement repart apres une panne, finance-service reconnait le doublon.
 */
public record EventPending(String eventId, Instant confirmedAt) {
}

package com.entrepreneurtn.marketing.messaging;

import java.time.Instant;
import java.util.Map;

/** Enveloppe JSON commune aux services EntrepreneurTN. */
public record DomainEvent(String id, String type, String source, Instant occurredAt, Map<String, Object> data) {
}

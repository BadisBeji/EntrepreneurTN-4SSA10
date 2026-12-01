package com.entrepreneurtn.legal.messaging;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Enveloppe commune des événements (JSON). type = nom de l'événement (ex. ProcedureCompleted),
 * source = service émetteur. Routing key RabbitMQ = type.
 */
public record DomainEvent(String id, String type, String source, Instant occurredAt, Map<String, Object> data) {

    public static DomainEvent of(String type, String source, Map<String, Object> data) {
        return new DomainEvent(UUID.randomUUID().toString(), type, source, Instant.now(), data);
    }
}

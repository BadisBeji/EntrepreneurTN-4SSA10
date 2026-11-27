package com.entrepreneurtn.template.messaging;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Enveloppe commune des evenements (JSON). type = nom de l'evenement (ex. ProcedureCompleted),
 * source = service emetteur. Routing key RabbitMQ = type.
 */
public record DomainEvent(String id, String type, String source, Instant occurredAt, Map<String, Object> data) {

    public static DomainEvent of(String type, String source, Map<String, Object> data) {
        return new DomainEvent(UUID.randomUUID().toString(), type, source, Instant.now(), data);
    }
}

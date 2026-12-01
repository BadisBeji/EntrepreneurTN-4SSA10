package com.entrepreneurtn.legal.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Publie les événements de legal-service sur l'exchange topic commun. L'envoi est "best effort" :
 * RabbitMQ indisponible ne doit jamais faire échouer ni annuler un changement de statut déjà enregistré.
 */
@Component
public class EventPublisher {

    public static final String EXCHANGE = "entrepreneurtn.events";
    public static final String PROCEDURE_COMPLETED = "ProcedureCompleted";

    private static final Logger log = LoggerFactory.getLogger(EventPublisher.class);

    private final RabbitTemplate rabbit;
    private final boolean enabled;

    public EventPublisher(RabbitTemplate rabbit, @Value("${app.messaging.enabled:false}") boolean enabled) {
        this.rabbit = rabbit;
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }

    /** Publie et renvoie false (sans lever d'exception) si la messagerie est désactivée ou en panne. */
    public boolean publishSafely(DomainEvent event) {
        if (!enabled) {
            log.info("Messagerie désactivée : événement {} non publié ({})", event.type(), event.data());
            return false;
        }
        try {
            rabbit.convertAndSend(EXCHANGE, event.type(), event);
            log.info("Événement publié : {} (routing key {})", event.type(), event.type());
            return true;
        } catch (AmqpException e) {
            log.warn("RabbitMQ indisponible : événement {} non publié ({})", event.type(), e.getMessage());
            return false;
        }
    }
}

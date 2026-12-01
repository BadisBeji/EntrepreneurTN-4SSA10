package com.entrepreneurtn.user.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Publie les evenements du service sur l'exchange commun (ASYNCHRONE). "Best effort" : RabbitMQ indisponible
 * ou desactive ne doit jamais faire echouer une inscription deja enregistree dans Keycloak.
 */
@Component
public class EventPublisher {

    public static final String EXCHANGE = "entrepreneurtn.events";
    public static final String USER_REGISTERED = "UserRegistered";

    private static final Logger log = LoggerFactory.getLogger(EventPublisher.class);

    private final RabbitTemplate rabbit;
    private final boolean enabled;

    public EventPublisher(RabbitTemplate rabbit, @Value("${app.messaging.enabled:false}") boolean enabled) {
        this.rabbit = rabbit;
        this.enabled = enabled;
    }

    /** Publie ; renvoie false (sans exception) si la messagerie est desactivee ou en panne. */
    public boolean publishSafely(DomainEvent event) {
        if (!enabled) {
            log.info("Messagerie désactivée : événement {} non publié", event.type());
            return false;
        }
        try {
            rabbit.convertAndSend(EXCHANGE, event.type(), event);
            log.info("Événement publié : {} -> {}", event.type(), event.data());
            return true;
        } catch (AmqpException e) {
            log.warn("RabbitMQ indisponible : événement {} non publié ({})", event.type(), e.getMessage());
            return false;
        }
    }
}

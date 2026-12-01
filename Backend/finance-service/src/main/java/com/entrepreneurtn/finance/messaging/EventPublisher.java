package com.entrepreneurtn.finance.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Publie un evenement sur l'exchange commun (ASYNCHRONE). Sans effet si app.messaging.enabled=false. */
@Component
public class EventPublisher {

    public static final String EXCHANGE = "entrepreneurtn.events";
    private static final Logger log = LoggerFactory.getLogger(EventPublisher.class);

    private final RabbitTemplate rabbit;
    private final boolean enabled;

    public EventPublisher(RabbitTemplate rabbit, @Value("${app.messaging.enabled:false}") boolean enabled) {
        this.rabbit = rabbit;
        this.enabled = enabled;
    }

    /** Routing key = type de l'evenement. */
    public void publish(DomainEvent event) {
        if (!enabled) {
            log.info("Messagerie désactivée : événement {} non publié", event.type());
            return;
        }
        rabbit.convertAndSend(EXCHANGE, event.type(), event);
        log.info("Événement publié : {} -> {}", event.type(), event.data());
    }
}

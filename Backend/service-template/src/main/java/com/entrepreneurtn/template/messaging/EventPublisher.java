package com.entrepreneurtn.template.messaging;

import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Publie sur l'exchange commun et garde en memoire les derniers evenements recus (pour les tests Swagger). */
@Component
public class EventPublisher {

    public static final String EXCHANGE = "entrepreneurtn.events";

    private final RabbitTemplate rabbit;
    private final boolean enabled;
    private final List<DomainEvent> received = new CopyOnWriteArrayList<>();

    public EventPublisher(RabbitTemplate rabbit, @Value("${app.messaging.enabled:false}") boolean enabled) {
        this.rabbit = rabbit;
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void publish(DomainEvent event) {
        rabbit.convertAndSend(EXCHANGE, event.type(), event);
    }

    void remember(DomainEvent event) {
        received.add(event);
        if (received.size() > 20) {
            received.remove(0);
        }
    }

    public List<DomainEvent> received() {
        return List.copyOf(received);
    }
}

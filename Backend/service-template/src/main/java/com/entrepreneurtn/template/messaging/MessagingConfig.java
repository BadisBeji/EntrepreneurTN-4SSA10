package com.entrepreneurtn.template.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

/**
 * Cote consommateur (actif avec app.messaging.enabled=true, RabbitMQ demarre).
 * Chaque service a SA file : <service>.queue, liee a l'exchange topic commun par les routing keys
 * de app.messaging.bindings (ex. ProcedureCompleted,InvoiceIssued). Modifie ces deux proprietes
 * et le listener ci-dessous pour ton service.
 */
@Configuration
@ConditionalOnProperty(name = "app.messaging.enabled", havingValue = "true")
public class MessagingConfig {

    private static final Logger log = LoggerFactory.getLogger(MessagingConfig.class);

    @Bean
    public TopicExchange eventsExchange() {
        return new TopicExchange(EventPublisher.EXCHANGE, true, false);
    }

    @Bean
    public Queue serviceQueue(@Value("${spring.application.name}") String name) {
        return new Queue(name + ".queue", true);
    }

    @Bean
    public Declarables bindings(Queue serviceQueue, TopicExchange eventsExchange,
                                @Value("${app.messaging.bindings:template.demo}") String[] keys) {
        List<Binding> result = new ArrayList<>();
        for (String key : keys) {
            result.add(BindingBuilder.bind(serviceQueue).to(eventsExchange).with(key.trim()));
        }
        return new Declarables(result);
    }

    @Bean
    public EventListener eventListener(EventPublisher publisher) {
        return new EventListener(publisher);
    }

    public static class EventListener {
        private final EventPublisher publisher;

        EventListener(EventPublisher publisher) {
            this.publisher = publisher;
        }

        @RabbitListener(queues = "#{serviceQueue.name}")
        public void onEvent(DomainEvent event) {
            log.info("Evenement recu : {} de {} -> {}", event.type(), event.source(), event.data());
            publisher.remember(event);
        }
    }
}

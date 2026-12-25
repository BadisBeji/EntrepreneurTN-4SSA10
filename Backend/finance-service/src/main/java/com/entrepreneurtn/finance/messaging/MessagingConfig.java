package com.entrepreneurtn.finance.messaging;

import com.entrepreneurtn.finance.service.FinanceService;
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
 * Cote consommateur (asynchrone) : file finance-service.queue liee a l'exchange topic commun pour OrderConfirmed
 * (supplier-service). Desactivable : app.messaging.enabled=false (tests, travail sans RabbitMQ).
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
    public Queue financeQueue(@Value("${spring.application.name}") String name) {
        return new Queue(name + ".queue", true);
    }

    @Bean
    public Declarables financeBindings(Queue financeQueue, TopicExchange eventsExchange,
                                       @Value("${app.messaging.bindings}") String[] keys) {
        List<Binding> bindings = new ArrayList<>();
        for (String key : keys) {
            bindings.add(BindingBuilder.bind(financeQueue).to(eventsExchange).with(key.trim()));
        }
        return new Declarables(bindings);
    }

    @Bean
    public EventListener eventListener(FinanceService service) {
        return new EventListener(service);
    }

    public static class EventListener {
        private final FinanceService service;

        EventListener(FinanceService service) {
            this.service = service;
        }

        @RabbitListener(queues = "#{financeQueue.name}")
        public void onEvent(DomainEvent event) {
            log.info("Événement reçu : {} de {} -> {}", event.type(), event.source(), event.data());
            service.handleEvent(event);
        }
    }
}

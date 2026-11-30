package com.entrepreneurtn.roadmap.messaging;

import com.entrepreneurtn.roadmap.service.RoadmapService;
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
 * Cote consommateur (asynchrone). File roadmap-service.queue liee a l'exchange topic commun
 * pour ProcedureCompleted (legal), InvoiceIssued (finance) et CampaignLaunched (marketing).
 * Desactivable pour les tests : app.messaging.enabled=false.
 */
@Configuration
@ConditionalOnProperty(name = "app.messaging.enabled", havingValue = "true")
public class MessagingConfig {

    public static final String EXCHANGE = "entrepreneurtn.events";
    private static final Logger log = LoggerFactory.getLogger(MessagingConfig.class);

    @Bean
    public TopicExchange eventsExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    public Queue roadmapQueue(@Value("${spring.application.name}") String name) {
        return new Queue(name + ".queue", true);
    }

    @Bean
    public Declarables roadmapBindings(Queue roadmapQueue, TopicExchange eventsExchange,
                                       @Value("${app.messaging.bindings}") String[] keys) {
        List<Binding> bindings = new ArrayList<>();
        for (String key : keys) {
            bindings.add(BindingBuilder.bind(roadmapQueue).to(eventsExchange).with(key.trim()));
        }
        return new Declarables(bindings);
    }

    @Bean
    public EventListener eventListener(RoadmapService service) {
        return new EventListener(service);
    }

    public static class EventListener {
        private final RoadmapService service;

        EventListener(RoadmapService service) {
            this.service = service;
        }

        @RabbitListener(queues = "#{roadmapQueue.name}")
        public void onEvent(DomainEvent event) {
            log.info("Événement reçu : {} de {} -> {}", event.type(), event.source(), event.data());
            service.handleEvent(event);
        }
    }
}

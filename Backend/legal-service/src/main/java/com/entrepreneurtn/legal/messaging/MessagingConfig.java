package com.entrepreneurtn.legal.messaging;

import com.entrepreneurtn.legal.service.LegalService;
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

import java.util.Arrays;
import java.util.List;

/**
 * Declare l'exchange topic commun et la file legal-service.queue, liee a ProjectDeleted (publie par
 * roadmap-service) : les suivis d'un projet supprime sont effaces. legal-service publie aussi
 * ProcedureCompleted sur le meme exchange, que roadmap-service ecoute.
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
    public Queue legalQueue(@Value("${spring.application.name}") String name) {
        return new Queue(name + ".queue", true);
    }

    @Bean
    public Declarables legalBindings(Queue legalQueue, TopicExchange eventsExchange,
                                     @Value("${app.messaging.bindings:ProjectDeleted}") String[] keys) {
        List<Binding> bindings = Arrays.stream(keys)
                .map(key -> BindingBuilder.bind(legalQueue).to(eventsExchange).with(key.trim())).toList();
        return new Declarables(bindings);
    }

    @Bean
    public EventListener eventListener(LegalService service) {
        return new EventListener(service);
    }

    public static class EventListener {
        private final LegalService service;

        EventListener(LegalService service) {
            this.service = service;
        }

        @RabbitListener(queues = "#{legalQueue.name}")
        public void onEvent(DomainEvent event) {
            if ("ProjectDeleted".equals(event.type()) && event.data() != null
                    && event.data().get("projectId") instanceof Number projectId) {
                int deleted = service.deleteProjectData(projectId.longValue());
                log.info("Projet {} supprime : {} suivi(s) efface(s)", projectId, deleted);
            } else {
                log.warn("Evenement ignore : {}", event);
            }
        }
    }
}

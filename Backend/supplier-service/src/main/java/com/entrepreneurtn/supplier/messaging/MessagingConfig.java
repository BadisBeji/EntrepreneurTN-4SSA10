package com.entrepreneurtn.supplier.messaging;

import com.entrepreneurtn.supplier.service.SupplierService;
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
import org.springframework.scheduling.annotation.EnableScheduling;

import java.util.Arrays;
import java.util.List;

/** File supplier-service.queue, liee a l'exchange commun pour ProjectDeleted (publie par roadmap-service). */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "app.messaging.enabled", havingValue = "true")
public class MessagingConfig {

    public static final String EXCHANGE = "entrepreneurtn.events";

    private static final Logger log = LoggerFactory.getLogger(MessagingConfig.class);

    @Bean
    public TopicExchange eventsExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    public Queue serviceQueue(@Value("${spring.application.name}") String name) {
        return new Queue(name + ".queue", true);
    }

    @Bean
    public Declarables bindings(Queue serviceQueue, TopicExchange eventsExchange,
                                @Value("${app.messaging.bindings}") String[] keys) {
        List<Binding> bindings = Arrays.stream(keys)
                .map(key -> BindingBuilder.bind(serviceQueue).to(eventsExchange).with(key.trim())).toList();
        return new Declarables(bindings);
    }

    @Bean
    public EventListener eventListener(SupplierService service) {
        return new EventListener(service);
    }

    public static class EventListener {
        private final SupplierService service;

        EventListener(SupplierService service) {
            this.service = service;
        }

        @RabbitListener(queues = "#{serviceQueue.name}")
        public void onEvent(DomainEvent event) {
            if ("ProjectDeleted".equals(event.type()) && event.data() != null
                    && event.data().get("projectId") instanceof Number projectId) {
                service.deleteProjectData(projectId.longValue());
                log.info("Projet {} supprimé : ses fournisseurs et commandes sont effacés", projectId);
            } else {
                log.warn("Événement ignoré : {}", event);
            }
        }
    }
}

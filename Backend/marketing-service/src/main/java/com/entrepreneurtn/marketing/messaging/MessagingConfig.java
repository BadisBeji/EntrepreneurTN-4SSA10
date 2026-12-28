package com.entrepreneurtn.marketing.messaging;

import com.entrepreneurtn.marketing.service.MarketingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "app.messaging.enabled", havingValue = "true")
public class MessagingConfig {

    public static final String EXCHANGE = "entrepreneurtn.events";
    public static final String PROJECT_DELETED = "ProjectDeleted";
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
    public Binding projectDeletedBinding(Queue serviceQueue, TopicExchange eventsExchange) {
        return BindingBuilder.bind(serviceQueue).to(eventsExchange).with(PROJECT_DELETED);
    }

    @Bean
    public ProjectDeletedListener projectDeletedListener(MarketingService service) {
        return new ProjectDeletedListener(service);
    }

    public static class ProjectDeletedListener {
        private final MarketingService service;

        ProjectDeletedListener(MarketingService service) {
            this.service = service;
        }

        @RabbitListener(queues = "#{serviceQueue.name}")
        public void onEvent(DomainEvent event) {
            if (event == null || !PROJECT_DELETED.equals(event.type())) {
                return;
            }
            Object rawProjectId = event.data() == null ? null : event.data().get("projectId");
            Long projectId = asLong(rawProjectId);
            if (projectId == null || projectId <= 0) {
                log.warn("Événement ProjectDeleted ignoré : projectId invalide ou manquant ({})", rawProjectId);
                return;
            }
            log.info("ProjectDeleted reçu pour le projet {} : suppression des données marketing.", projectId);
            service.deleteProjectData(projectId);
        }

        private static Long asLong(Object value) {
            if (value instanceof Number n) {
                return n.longValue();
            }
            if (value instanceof String s) {
                try {
                    return Long.valueOf(s.trim());
                } catch (NumberFormatException ignored) {
                    return null;
                }
            }
            return null;
        }
    }
}

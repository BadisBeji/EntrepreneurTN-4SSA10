package com.entrepreneurtn.legal.messaging;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Déclare l'exchange topic commun (durable). legal-service ne consomme aucun événement :
 * il publie ProcedureCompleted, que roadmap-service écoute.
 */
@Configuration
@ConditionalOnProperty(name = "app.messaging.enabled", havingValue = "true")
public class MessagingConfig {

    @Bean
    public TopicExchange eventsExchange() {
        return new TopicExchange(EventPublisher.EXCHANGE, true, false);
    }
}

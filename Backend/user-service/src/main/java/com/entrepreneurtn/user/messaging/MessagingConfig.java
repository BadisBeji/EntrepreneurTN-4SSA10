package com.entrepreneurtn.user.messaging;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * user-service ne fait que PUBLIER (UserRegistered) : il declare l'exchange commun, sans file ni liaison.
 * Un futur service interesse (ex. notification) creera sa propre file liee a la cle UserRegistered.
 */
@Configuration
@ConditionalOnProperty(name = "app.messaging.enabled", havingValue = "true")
public class MessagingConfig {

    @Bean
    public TopicExchange eventsExchange() {
        return new TopicExchange(EventPublisher.EXCHANGE, true, false);
    }
}

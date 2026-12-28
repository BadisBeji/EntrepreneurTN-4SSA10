package com.entrepreneurtn.funding.messaging;

import com.entrepreneurtn.funding.service.FundingService;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import java.util.ArrayList;
import java.util.List;

@Configuration
@ConditionalOnProperty(name = "app.messaging.enabled", havingValue = "true")
public class MessagingConfig {
    public static final String EXCHANGE = "entrepreneurtn.events";
    @Bean public TopicExchange eventsExchange() { return new TopicExchange(EXCHANGE, true, false); }
    @Bean public Queue fundingQueue(@Value("${spring.application.name}") String name) {
        return new Queue(name + ".queue", true);
    }
    @Bean public Declarables fundingBindings(Queue fundingQueue, TopicExchange eventsExchange,
                                             @Value("${app.messaging.bindings}") String[] keys) {
        List<Binding> bindings = new ArrayList<>();
        for (String key : keys) bindings.add(BindingBuilder.bind(fundingQueue).to(eventsExchange).with(key.trim()));
        return new Declarables(bindings);
    }
    @Bean public Listener fundingListener(FundingService service) { return new Listener(service); }
    public static class Listener {
        private final FundingService service;
        public Listener(FundingService service) { this.service = service; }
        @RabbitListener(queues = "#{fundingQueue.name}")
        public void receive(DomainEvent event) { service.handleEvent(event); }
    }
}

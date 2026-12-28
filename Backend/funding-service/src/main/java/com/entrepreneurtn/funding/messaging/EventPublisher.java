package com.entrepreneurtn.funding.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

@Component
public class EventPublisher {
    private static final Logger log = LoggerFactory.getLogger(EventPublisher.class);
    private final RabbitTemplate rabbit;
    private final boolean enabled;
    public EventPublisher(RabbitTemplate rabbit, @Value("${app.messaging.enabled:false}") boolean enabled) {
        this.rabbit = rabbit; this.enabled = enabled;
    }
    public record FundingGrantedEvent(Long projectId, Long applicationId, Long programId,
                                      BigDecimal grantedAmount, Instant grantedAt) {}
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onGranted(FundingGrantedEvent e) {
        if (!enabled) return;
        var event = DomainEvent.of("FundingGranted", "funding-service", Map.of(
                "projectId", e.projectId(), "applicationId", e.applicationId(), "programId", e.programId(),
                "grantedAmount", e.grantedAmount(), "grantedAt", e.grantedAt()));
        try {
            rabbit.convertAndSend(MessagingConfig.EXCHANGE, event.type(), event);
            log.info("Événement publié : {} -> {}", event.type(), event.data());
        } catch (AmqpException ex) {
            log.warn("RabbitMQ indisponible : événement {} non publié ({})", event.type(), ex.getMessage());
        }
    }
}

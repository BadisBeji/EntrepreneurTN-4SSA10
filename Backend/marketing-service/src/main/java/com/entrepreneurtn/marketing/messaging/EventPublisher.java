package com.entrepreneurtn.marketing.messaging;

import com.entrepreneurtn.marketing.domain.PendingLaunchRepository;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
@ConditionalOnProperty(name = "app.messaging.enabled", havingValue = "true")
public class EventPublisher {

    private final RabbitTemplate rabbit;
    private final PendingLaunchRepository pendingLaunches;

    public EventPublisher(RabbitTemplate rabbit, PendingLaunchRepository pendingLaunches) {
        this.rabbit = rabbit;
        this.pendingLaunches = pendingLaunches;
    }

    @Scheduled(fixedDelayString = "${app.messaging.publish-delay-ms:1000}")
    @Transactional
    public void publishPendingLaunch() {
        pendingLaunches.findFirstByOrderByIdAsc().ifPresent(launch -> {
            DomainEvent event = new DomainEvent(launch.getEventId(), "CampaignLaunched", "marketing-service",
                    launch.getLaunchedAt(), Map.of("projectId", launch.getProjectId(),
                            "campaignId", launch.getCampaignId(), "launchedAt", launch.getLaunchedAt()));
            publishAndConfirm(event);
            pendingLaunches.delete(launch);
        });
    }

    private void publishAndConfirm(DomainEvent event) {
        CorrelationData correlation = new CorrelationData(event.id());
        rabbit.convertAndSend(MessagingConfig.EXCHANGE, event.type(), event, correlation);
        try {
            CorrelationData.Confirm confirmation = correlation.getFuture().get(5, TimeUnit.SECONDS);
            if (!confirmation.isAck()) {
                throw new AmqpException("Publication refusée par RabbitMQ : " + confirmation.getReason());
            }
            if (correlation.getReturned() != null) {
                throw new AmqpException("Aucune file liée à la clé " + event.type());
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AmqpException("Attente de la confirmation RabbitMQ interrompue", ex);
        } catch (ExecutionException | TimeoutException ex) {
            throw new AmqpException("Confirmation RabbitMQ indisponible", ex);
        }
    }
}

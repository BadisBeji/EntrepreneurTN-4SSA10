package com.entrepreneurtn.marketing.messaging;

import com.entrepreneurtn.marketing.domain.PendingLaunch;
import com.entrepreneurtn.marketing.domain.PendingLaunchRepository;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EventPublisherTest {

    @Test
    void retriesRejectedPublicationWithTheSameEventId() {
        PendingLaunchRepository launches = mock(PendingLaunchRepository.class);
        RabbitTemplate rabbit = mock(RabbitTemplate.class);
        EventPublisher publisher = new EventPublisher(rabbit, launches);
        Instant time = Instant.parse("2026-11-29T12:00:00Z");
        PendingLaunch launch = new PendingLaunch("launch-id", 12L, 34L, time);
        DomainEvent expected = new DomainEvent("launch-id", "CampaignLaunched", "marketing-service", time,
                Map.of("projectId", 12L, "campaignId", 34L, "launchedAt", time));
        when(launches.findFirstByOrderByIdAsc()).thenReturn(Optional.of(launch));
        doAnswer(invocation -> {
            invocation.getArgument(3, CorrelationData.class).getFuture()
                    .complete(new CorrelationData.Confirm(false, "broker unavailable"));
            return null;
        }).doAnswer(invocation -> {
            invocation.getArgument(3, CorrelationData.class).getFuture()
                    .complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbit).convertAndSend(eq("entrepreneurtn.events"), eq("CampaignLaunched"), eq(expected),
                any(CorrelationData.class));

        assertThatThrownBy(publisher::publishPendingLaunch).isInstanceOf(AmqpException.class);
        verify(launches, never()).delete(launch);

        publisher.publishPendingLaunch();
        verify(rabbit, times(2)).convertAndSend(eq("entrepreneurtn.events"), eq("CampaignLaunched"), eq(expected),
                any(CorrelationData.class));
        verify(launches).delete(launch);
    }
}

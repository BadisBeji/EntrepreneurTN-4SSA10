package com.entrepreneurtn.marketing.messaging;

import com.entrepreneurtn.marketing.service.MarketingService;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Map;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class ProjectDeletedListenerTest {

    @Test
    void deletesProjectDataWhenProjectDeletedEventReceived() {
        MarketingService service = mock(MarketingService.class);
        MessagingConfig.ProjectDeletedListener listener = new MessagingConfig.ProjectDeletedListener(service);

        listener.onEvent(new DomainEvent("evt-1", "ProjectDeleted", "roadmap-service",
                Instant.now(), Map.of("projectId", 42)));

        verify(service).deleteProjectData(42L);
    }

    @Test
    void ignoresOtherEventsAndInvalidPayload() {
        MarketingService service = mock(MarketingService.class);
        MessagingConfig.ProjectDeletedListener listener = new MessagingConfig.ProjectDeletedListener(service);

        listener.onEvent(null);
        listener.onEvent(new DomainEvent("evt-2", "CampaignLaunched", "marketing-service",
                Instant.now(), Map.of("projectId", 42)));
        listener.onEvent(new DomainEvent("evt-3", "ProjectDeleted", "roadmap-service",
                Instant.now(), Map.of("projectId", "not-a-number")));
        listener.onEvent(new DomainEvent("evt-4", "ProjectDeleted", "roadmap-service",
                Instant.now(), Map.of("projectId", 0)));
        listener.onEvent(new DomainEvent("evt-5", "ProjectDeleted", "roadmap-service",
                Instant.now(), Map.of("projectId", -7)));

        verifyNoInteractions(service);
    }

    @Test
    void parsesStringProjectId() {
        MarketingService service = mock(MarketingService.class);
        MessagingConfig.ProjectDeletedListener listener = new MessagingConfig.ProjectDeletedListener(service);

        listener.onEvent(new DomainEvent("evt-6", "ProjectDeleted", "roadmap-service",
                Instant.now(), Map.of("projectId", "42")));

        verify(service).deleteProjectData(42L);
    }
}

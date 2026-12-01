package com.entrepreneurtn.marketing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import java.time.Instant;

@Entity
public class PendingLaunch {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 36)
    private String eventId;

    @Column(nullable = false)
    private Long projectId;

    @Column(nullable = false)
    private Long campaignId;

    @Column(nullable = false)
    private Instant launchedAt;

    protected PendingLaunch() {
    }

    public PendingLaunch(String eventId, Long projectId, Long campaignId, Instant launchedAt) {
        this.eventId = eventId;
        this.projectId = projectId;
        this.campaignId = campaignId;
        this.launchedAt = launchedAt;
    }

    public Long getId() {
        return id;
    }

    public String getEventId() {
        return eventId;
    }

    public Long getProjectId() {
        return projectId;
    }

    public Long getCampaignId() {
        return campaignId;
    }

    public Instant getLaunchedAt() {
        return launchedAt;
    }
}

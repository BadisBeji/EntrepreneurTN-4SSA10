package com.entrepreneurtn.marketing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import java.time.LocalDate;

@Entity
public class WatchEntry {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long competitorId;

    @Column(nullable = false)
    private String title;

    @Column(length = 2048)
    private String sourceUrl;

    @Column(columnDefinition = "TEXT")
    private String summary;

    private LocalDate observedAt;

    protected WatchEntry() {
    }

    public WatchEntry(Long competitorId, String title, String sourceUrl, String summary, LocalDate observedAt) {
        this.competitorId = competitorId;
        this.title = title;
        this.sourceUrl = sourceUrl;
        this.summary = summary;
        this.observedAt = observedAt;
    }

    public Long getId() {
        return id;
    }

    public Long getCompetitorId() {
        return competitorId;
    }

    public String getTitle() {
        return title;
    }

    public String getSourceUrl() {
        return sourceUrl;
    }

    public String getSummary() {
        return summary;
    }

    public LocalDate getObservedAt() {
        return observedAt;
    }
}

package com.entrepreneurtn.funding.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "processed_events")
public class ProcessedEvent {
    @Id @Column(length = 64)
    public String id;
    @Column(nullable = false)
    public Instant processedAt;
    protected ProcessedEvent() {}
    public ProcessedEvent(String id) {
        this.id = id;
        this.processedAt = Instant.now();
    }
}

package com.entrepreneurtn.finance.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** Evenements deja traites : un meme evenement recu deux fois n'a d'effet qu'une fois (idempotence). */
@Entity
@Table(name = "processed_events")
public class ProcessedEvent {

    @Id
    @Column(length = 64)
    private String id;

    private Instant processedAt = Instant.now();

    protected ProcessedEvent() {
    }

    public ProcessedEvent(String id) {
        this.id = id;
    }

    public String getId() { return id; }
    public Instant getProcessedAt() { return processedAt; }
}

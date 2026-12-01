package com.entrepreneurtn.legal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

/**
 * Suivi d'une démarche du catalogue pour un projet de roadmap-service.
 * Un seul suivi par couple (projet, démarche) : voir la contrainte unique.
 */
@Entity
@Table(name = "trackings",
        uniqueConstraints = @UniqueConstraint(name = "uk_tracking_project_procedure",
                columnNames = {"project_id", "procedure_id"}))
public class Tracking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Identifiant du projet dans roadmap-service (pas de clé étrangère : une base par service). */
    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "procedure_id", nullable = false)
    private Long procedureId;

    /** Identifiant Keycloak de l'utilisateur qui a ouvert le suivi (claim sub, un UUID). */
    @Column(name = "owner_id", nullable = false, length = 36)
    private String ownerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TrackingStatus status = TrackingStatus.IN_PROGRESS;

    private Instant startedAt = Instant.now();

    private Instant completedAt;

    protected Tracking() {
    }

    public Tracking(Long projectId, Long procedureId, String ownerId) {
        this.projectId = projectId;
        this.procedureId = procedureId;
        this.ownerId = ownerId;
    }

    /**
     * Change le statut et renvoie true si la démarche vient d'être terminée
     * (c'est le seul cas où l'événement ProcedureCompleted doit être publié).
     */
    public boolean changeStatus(TrackingStatus newStatus) {
        boolean justCompleted = newStatus == TrackingStatus.COMPLETED && status != TrackingStatus.COMPLETED;
        status = newStatus;
        if (newStatus == TrackingStatus.COMPLETED) {
            if (completedAt == null) {
                completedAt = Instant.now();
            }
        } else {
            completedAt = null;
        }
        if (newStatus == TrackingStatus.NOT_STARTED) {
            startedAt = null;
        } else if (startedAt == null) {
            startedAt = Instant.now();
        }
        return justCompleted;
    }

    public Long getId() { return id; }
    public Long getProjectId() { return projectId; }
    public Long getProcedureId() { return procedureId; }
    public String getOwnerId() { return ownerId; }
    public TrackingStatus getStatus() { return status; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getCompletedAt() { return completedAt; }
}

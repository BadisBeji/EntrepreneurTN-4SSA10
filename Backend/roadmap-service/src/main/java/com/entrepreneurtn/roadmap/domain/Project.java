package com.entrepreneurtn.roadmap.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "projects")
public class Project {

    public enum Type { INDIVIDUEL, SOCIETE, STARTUP }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Identifiant Keycloak de l'utilisateur (claim sub, un UUID). */
    @Column(nullable = false, length = 36)
    private String ownerId;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String sector;

    private String region;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Type projectType;

    @Column(nullable = false)
    private Instant createdAt = Instant.now();

    protected Project() {
    }

    public Project(String ownerId, String name, String sector, String region, Type projectType) {
        this.ownerId = ownerId;
        this.name = name;
        this.sector = sector;
        this.region = region;
        this.projectType = projectType;
    }

    public Long getId() { return id; }
    public String getOwnerId() { return ownerId; }
    public String getName() { return name; }
    public String getSector() { return sector; }
    public String getRegion() { return region; }
    public Type getProjectType() { return projectType; }
    public Instant getCreatedAt() { return createdAt; }
}

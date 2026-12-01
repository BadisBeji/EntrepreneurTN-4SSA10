package com.entrepreneurtn.marketing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;


@Entity
public class Competitor {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long projectId;

    @Column(nullable = false)
    private String name;

    @Column(length = 2048)
    private String website;

    @Column(columnDefinition = "TEXT")
    private String notes;

    protected Competitor() {
    }

    public Competitor(Long projectId, String name, String website, String notes) {
        this.projectId = projectId;
        this.name = name;
        this.website = website;
        this.notes = notes;
    }

    public Long getId() {
        return id;
    }

    public Long getProjectId() {
        return projectId;
    }

    public String getName() {
        return name;
    }

    public String getWebsite() {
        return website;
    }

    public String getNotes() {
        return notes;
    }
}

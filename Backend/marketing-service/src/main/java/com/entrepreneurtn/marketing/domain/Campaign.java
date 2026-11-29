package com.entrepreneurtn.marketing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
public class Campaign {
    public enum Channel { SOCIAL, EMAIL, EVENT, OTHER }

    public enum Status { DRAFT, ACTIVE, DONE }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long projectId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Channel channel;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String objective;

    @Column(precision = 12, scale = 3)
    private BigDecimal budget;

    private LocalDate startDate;

    private LocalDate endDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    protected Campaign() {
    }

    public Campaign(Long projectId, Channel channel, String objective, BigDecimal budget,
                    LocalDate startDate, LocalDate endDate) {
        this.projectId = projectId;
        this.channel = channel;
        this.objective = objective;
        this.budget = budget;
        this.startDate = startDate;
        this.endDate = endDate;
        this.status = Status.DRAFT;
    }

    public Long getId() {
        return id;
    }

    public Long getProjectId() {
        return projectId;
    }

    public Channel getChannel() {
        return channel;
    }

    public String getObjective() {
        return objective;
    }

    public BigDecimal getBudget() {
        return budget;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public Status getStatus() {
        return status;
    }

    public void changeStatus(Status status) {
        this.status = status;
    }
}

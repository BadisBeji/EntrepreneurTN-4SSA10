package com.entrepreneurtn.finance.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Un apport au capital : en numeraire (CASH) ou en nature (IN_KIND). */
@Entity
@Table(name = "capital_contributions")
public class CapitalContribution {

    public enum Kind { CASH, IN_KIND }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long projectId;

    @Column(nullable = false, length = 36)
    private String ownerId;

    @Column(nullable = false)
    private String contributorName;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal amount;

    @Column(nullable = false)
    private LocalDate contributionDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Kind kind;

    protected CapitalContribution() {
    }

    public CapitalContribution(Long projectId, String ownerId, String contributorName, BigDecimal amount,
                               LocalDate contributionDate, Kind kind) {
        this.projectId = projectId;
        this.ownerId = ownerId;
        this.contributorName = contributorName;
        this.amount = amount;
        this.contributionDate = contributionDate;
        this.kind = kind;
    }

    public Long getId() { return id; }
    public Long getProjectId() { return projectId; }
    public String getOwnerId() { return ownerId; }
    public String getContributorName() { return contributorName; }
    public BigDecimal getAmount() { return amount; }
    public LocalDate getContributionDate() { return contributionDate; }
    public Kind getKind() { return kind; }
}

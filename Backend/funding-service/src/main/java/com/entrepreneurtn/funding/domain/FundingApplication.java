package com.entrepreneurtn.funding.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import com.entrepreneurtn.funding.domain.Types.Status;

@Entity
@Table(name = "funding_applications", indexes = {
        @Index(name = "idx_funding_project", columnList = "project_id")})
public class FundingApplication {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;
    @Column(name = "project_id", nullable = false)
    public Long projectId;
    @Column(nullable = false, length = 36)
    public String ownerId;
    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "program_id", nullable = false)
    public FundingProgram program;
    @Column(nullable = false, precision = 12, scale = 3)
    public BigDecimal requestedAmount;
    @Column(precision = 12, scale = 3)
    public BigDecimal grantedAmount;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20)
    public Status status = Status.DRAFT;
    @Column(length = 1000)
    public String notes;
    @Column(nullable = false)
    public Instant createdAt = Instant.now();
    public Instant submittedAt;
    public Instant decidedAt;
    @Version
    public long version;
}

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

/** Un revenu (INCOME) ou une depense (EXPENSE) d'un projet. Table "transactions". */
@Entity
@Table(name = "transactions")
public class FinancialTransaction {

    public enum Type { INCOME, EXPENSE }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long projectId;

    /** Proprietaire (sub Keycloak). Peut etre nul pour une depense creee par un evenement sans proprietaire connu : visible des ADMIN seulement. */
    @Column(length = 36)
    private String ownerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Type type;

    private String category;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal amount;

    @Column(nullable = false)
    private LocalDate date;

    @Column(length = 500)
    private String description;

    protected FinancialTransaction() {
    }

    public FinancialTransaction(Long projectId, String ownerId, Type type, String category, BigDecimal amount,
                                LocalDate date, String description) {
        this.projectId = projectId;
        this.ownerId = ownerId;
        this.type = type;
        this.category = category;
        this.amount = amount;
        this.date = date;
        this.description = description;
    }

    public Long getId() { return id; }
    public Long getProjectId() { return projectId; }
    public String getOwnerId() { return ownerId; }
    public Type getType() { return type; }
    public String getCategory() { return category; }
    public BigDecimal getAmount() { return amount; }
    public LocalDate getDate() { return date; }
    public String getDescription() { return description; }
}

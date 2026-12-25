package com.entrepreneurtn.finance.domain;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Entity
@Table(name = "invoices")
public class Invoice {

    public enum Status {
        DRAFT, SENT, PAID, OVERDUE, CANCELLED;

        /** Transitions autorisees : DRAFT -> SENT | CANCELLED ; SENT -> PAID | OVERDUE | CANCELLED ; OVERDUE -> PAID | CANCELLED. */
        public boolean canGoTo(Status target) {
            return switch (this) {
                case DRAFT -> Set.of(SENT, CANCELLED).contains(target);
                case SENT -> Set.of(PAID, OVERDUE, CANCELLED).contains(target);
                case OVERDUE -> Set.of(PAID, CANCELLED).contains(target);
                case PAID, CANCELLED -> false;
            };
        }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long projectId;

    /** Identifiant Keycloak du createur (claim sub, UUID). */
    @Column(nullable = false, length = 36)
    private String ownerId;

    /** Numero lisible, ex. INV-2026-00012 (genere apres l'insertion, car il contient l'id). */
    @Column(unique = true, length = 30)
    private String number;

    @Column(nullable = false)
    private String clientName;

    @Column(nullable = false)
    private LocalDate issueDate;

    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.DRAFT;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal totalAmount;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "invoice_lines", joinColumns = @JoinColumn(name = "invoice_id"))
    private List<InvoiceLine> lines = new ArrayList<>();

    protected Invoice() {
    }

    public Invoice(Long projectId, String ownerId, String clientName, LocalDate issueDate, LocalDate dueDate,
                   List<InvoiceLine> lines) {
        this.projectId = projectId;
        this.ownerId = ownerId;
        this.clientName = clientName;
        this.issueDate = issueDate;
        this.dueDate = dueDate;
        this.lines = new ArrayList<>(lines);
        this.totalAmount = lines.stream().map(InvoiceLine::total).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public void assignNumber() {
        this.number = String.format("INV-%d-%05d", issueDate.getYear(), id);
    }

    public Long getId() { return id; }
    public Long getProjectId() { return projectId; }
    public String getOwnerId() { return ownerId; }
    public String getNumber() { return number; }
    public String getClientName() { return clientName; }
    public LocalDate getIssueDate() { return issueDate; }
    public LocalDate getDueDate() { return dueDate; }
    public Status getStatus() { return status; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public List<InvoiceLine> getLines() { return lines; }

    public void setStatus(Status status) { this.status = status; }
}

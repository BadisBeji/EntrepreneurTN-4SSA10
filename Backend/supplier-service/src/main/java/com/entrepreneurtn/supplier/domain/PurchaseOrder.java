package com.entrepreneurtn.supplier.domain;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Commande d'achat : un seul document contient l'en-tete, les lignes et l'evenement en attente. */
@Document("purchase_orders")
@CompoundIndex(name = "project_owner", def = "{'projectId': 1, 'ownerId': 1}")
public class PurchaseOrder {

    public enum Status {
        DRAFT, CONFIRMED, DELIVERED, CANCELLED;

        public boolean canGoTo(Status next) {
            return switch (this) {
                case DRAFT -> next == CONFIRMED || next == CANCELLED;
                case CONFIRMED -> next == DELIVERED || next == CANCELLED;
                case DELIVERED, CANCELLED -> false;
            };
        }
    }

    @Id
    private String id;
    private final Long projectId;
    private final String ownerId;
    private final String supplierId;
    @Indexed(unique = true)
    private final String orderNumber;
    private final LocalDate orderDate;
    private final Status status;
    private final List<OrderLine> lines;
    @Field(targetType = FieldType.DECIMAL128)
    private final BigDecimal totalAmount;
    /** Absent sauf entre la confirmation et la publication de OrderConfirmed. */
    @Indexed(sparse = true)
    private final EventPending eventPending;

    public PurchaseOrder(Long projectId, String ownerId, String supplierId, String orderNumber, LocalDate orderDate,
                         Status status, List<OrderLine> lines, BigDecimal totalAmount, EventPending eventPending) {
        this.projectId = projectId;
        this.ownerId = ownerId;
        this.supplierId = supplierId;
        this.orderNumber = orderNumber;
        this.orderDate = orderDate;
        this.status = status;
        this.lines = lines;
        this.totalAmount = totalAmount;
        this.eventPending = eventPending;
    }

    public String getId() {
        return id;
    }

    public Long getProjectId() {
        return projectId;
    }

    public String getOwnerId() {
        return ownerId;
    }

    public String getSupplierId() {
        return supplierId;
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public LocalDate getOrderDate() {
        return orderDate;
    }

    public Status getStatus() {
        return status;
    }

    public List<OrderLine> getLines() {
        return lines;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public EventPending getEventPending() {
        return eventPending;
    }
}

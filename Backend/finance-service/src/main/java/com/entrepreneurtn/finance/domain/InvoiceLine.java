package com.entrepreneurtn.finance.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Ligne d'une facture. vatRate est un pourcentage (19 = 19 %). */
@Embeddable
public class InvoiceLine {

    @Column(nullable = false)
    private String description;

    @Column(nullable = false)
    private int quantity;

    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal unitPrice;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal vatRate;

    protected InvoiceLine() {
    }

    public InvoiceLine(String description, int quantity, BigDecimal unitPrice, BigDecimal vatRate) {
        this.description = description;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.vatRate = vatRate == null ? BigDecimal.ZERO : vatRate;
    }

    /** quantite x prix unitaire x (1 + TVA / 100), arrondi a 3 decimales (millimes). */
    public BigDecimal total() {
        BigDecimal ht = unitPrice.multiply(BigDecimal.valueOf(quantity));
        BigDecimal ttc = ht.multiply(BigDecimal.ONE.add(vatRate.divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP)));
        return ttc.setScale(3, RoundingMode.HALF_UP);
    }

    public String getDescription() { return description; }
    public int getQuantity() { return quantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public BigDecimal getVatRate() { return vatRate; }
}

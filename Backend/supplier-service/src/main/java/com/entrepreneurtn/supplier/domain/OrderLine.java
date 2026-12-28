package com.entrepreneurtn.supplier.domain;

import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

import java.math.BigDecimal;

/** Ligne imbriquee dans le document de la commande : pas de @Document, elle n'existe pas seule. */
public class OrderLine {

    private final String description;
    private final int quantity;
    @Field(targetType = FieldType.DECIMAL128)
    private final BigDecimal unitPrice;

    public OrderLine(String description, int quantity, BigDecimal unitPrice) {
        this.description = description;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
    }

    public BigDecimal total() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity));
    }

    public String getDescription() {
        return description;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }
}

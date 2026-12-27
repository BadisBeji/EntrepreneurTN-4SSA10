package com.entrepreneurtn.supplier.web;

import com.entrepreneurtn.supplier.domain.OrderLine;
import com.entrepreneurtn.supplier.domain.PurchaseOrder;
import com.entrepreneurtn.supplier.domain.Supplier;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** DTO de l'API (contrat : openapi.yaml). Les documents MongoDB ne sortent jamais du service. */
public final class Dtos {

    private Dtos() {
    }

    public record SupplierRequest(@NotNull @Positive Long projectId, @NotBlank @Size(max = 255) String name,
                                  @Size(max = 255) String category, @Email @Size(max = 255) String contactEmail,
                                  @Size(max = 50) String phone, @Size(max = 16000) String notes) {
    }

    public record SupplierResponse(String id, Long projectId, String name, String category, String contactEmail,
                                   String phone, String notes) {
        public static SupplierResponse of(Supplier s) {
            return new SupplierResponse(s.getId(), s.getProjectId(), s.getName(), s.getCategory(),
                    s.getContactEmail(), s.getPhone(), s.getNotes());
        }
    }

    public record OrderLineDto(@NotBlank @Size(max = 500) String description, @NotNull @Positive Integer quantity,
                               @NotNull @Positive @Digits(integer = 9, fraction = 3) BigDecimal unitPrice) {
        public static OrderLineDto of(OrderLine line) {
            return new OrderLineDto(line.getDescription(), line.getQuantity(), line.getUnitPrice());
        }

        public OrderLine toEntity() {
            return new OrderLine(description.strip(), quantity, unitPrice);
        }
    }

    /** Pas de total ici : il est calcule par le serveur. orderDate absente = aujourd'hui. */
    public record OrderRequest(@NotNull @Positive Long projectId, @NotBlank String supplierId, LocalDate orderDate,
                               @NotEmpty @Size(max = 100) List<@NotNull @Valid OrderLineDto> lines) {
    }

    public record OrderResponse(String id, Long projectId, String supplierId, String orderNumber, LocalDate orderDate,
                                PurchaseOrder.Status status, BigDecimal totalAmount, List<OrderLineDto> lines) {
        public static OrderResponse of(PurchaseOrder o) {
            return new OrderResponse(o.getId(), o.getProjectId(), o.getSupplierId(), o.getOrderNumber(),
                    o.getOrderDate(), o.getStatus(), o.getTotalAmount(),
                    o.getLines().stream().map(OrderLineDto::of).toList());
        }
    }

    public record OrderStatusUpdate(@NotNull PurchaseOrder.Status status) {
    }
}

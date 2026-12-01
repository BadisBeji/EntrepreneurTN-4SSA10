package com.entrepreneurtn.finance.web;

import com.entrepreneurtn.finance.domain.CapitalContribution;
import com.entrepreneurtn.finance.domain.FinancialTransaction;
import com.entrepreneurtn.finance.domain.Invoice;
import com.entrepreneurtn.finance.domain.InvoiceLine;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** DTO de l'API (le contrat est Backend/finance-service/openapi.yaml). Les entites JPA ne sortent jamais du service. */
public final class Dtos {

    private Dtos() {
    }

    // ------------------------------------------------------------ factures

    /** vatRate : pourcentage (19 pour 19 %), 0 par defaut. */
    public record InvoiceLineDto(@NotBlank String description,
                                 @Min(1) int quantity,
                                 @NotNull @PositiveOrZero @Digits(integer = 9, fraction = 3) BigDecimal unitPrice,
                                 @DecimalMin("0") @DecimalMax("100") BigDecimal vatRate) {
        public static InvoiceLineDto of(InvoiceLine l) {
            return new InvoiceLineDto(l.getDescription(), l.getQuantity(), l.getUnitPrice(), l.getVatRate());
        }

        public InvoiceLine toEntity() {
            return new InvoiceLine(description, quantity, unitPrice, vatRate);
        }
    }

    public record InvoiceRequest(@NotNull Long projectId, @NotBlank String clientName, @NotNull LocalDate issueDate,
                                 LocalDate dueDate, @NotEmpty List<@Valid InvoiceLineDto> lines) {
    }

    public record InvoiceResponse(Long id, Long projectId, String number, String clientName, LocalDate issueDate,
                                  LocalDate dueDate, Invoice.Status status, BigDecimal totalAmount,
                                  List<InvoiceLineDto> lines) {
        public static InvoiceResponse of(Invoice i) {
            return new InvoiceResponse(i.getId(), i.getProjectId(), i.getNumber(), i.getClientName(), i.getIssueDate(),
                    i.getDueDate(), i.getStatus(), i.getTotalAmount(),
                    i.getLines().stream().map(InvoiceLineDto::of).toList());
        }
    }

    public record InvoiceStatusUpdate(@NotNull Invoice.Status status) {
    }

    // ------------------------------------------------------------ transactions

    public record TransactionRequest(@NotNull Long projectId, @NotNull FinancialTransaction.Type type, String category,
                                     @NotNull @Positive @Digits(integer = 9, fraction = 3) BigDecimal amount,
                                     @NotNull LocalDate date, String description) {
    }

    public record TransactionResponse(Long id, Long projectId, FinancialTransaction.Type type, String category,
                                      BigDecimal amount, LocalDate date, String description) {
        public static TransactionResponse of(FinancialTransaction t) {
            return new TransactionResponse(t.getId(), t.getProjectId(), t.getType(), t.getCategory(), t.getAmount(),
                    t.getDate(), t.getDescription());
        }
    }

    public record SummaryResponse(BigDecimal totalIncome, BigDecimal totalExpense, BigDecimal balance) {
    }

    // ------------------------------------------------------------ capital

    public record ContributionRequest(@NotNull Long projectId, @NotBlank String contributorName,
                                      @NotNull @Positive @Digits(integer = 9, fraction = 3) BigDecimal amount,
                                      @NotNull LocalDate contributionDate, @NotNull CapitalContribution.Kind kind) {
    }

    public record ContributionResponse(Long id, Long projectId, String contributorName, BigDecimal amount,
                                       LocalDate contributionDate, CapitalContribution.Kind kind) {
        public static ContributionResponse of(CapitalContribution c) {
            return new ContributionResponse(c.getId(), c.getProjectId(), c.getContributorName(), c.getAmount(),
                    c.getContributionDate(), c.getKind());
        }
    }

    public record CapitalResponse(Long projectId, BigDecimal totalCapital, List<ContributionResponse> contributions) {
    }
}

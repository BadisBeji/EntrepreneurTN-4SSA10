package com.entrepreneurtn.funding.web;

import com.entrepreneurtn.funding.domain.Types.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;

public final class Dtos {
    private Dtos() {}
    public record ProgramRequest(@NotBlank @Size(max = 150) String name,
            @NotBlank @Size(max = 150) String organization, @NotNull Kind kind,
            @DecimalMin("0") @Digits(integer = 9, fraction = 3) BigDecimal minAmount,
            @DecimalMin("0") @Digits(integer = 9, fraction = 3) BigDecimal maxAmount,
            @NotEmpty Set<@NotNull ProjectType> eligibleProjectTypes,
            @Size(max = 2000) String description, @Size(max = 300) String infoUrl) {}
    public record ProgramResponse(Long id, String name, String organization, Kind kind,
            BigDecimal minAmount, BigDecimal maxAmount, Set<ProjectType> eligibleProjectTypes,
            String description, String infoUrl, boolean toVerify) {}
    public record EligibilityResponse(ProgramResponse program, String reason, boolean alreadyApplied) {}
    public record ApplicationRequest(@NotNull @Positive Long projectId, @NotNull @Positive Long programId,
            @NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 9, fraction = 3)
            BigDecimal requestedAmount, @Size(max = 1000) String notes) {}
    public record ApplicationResponse(Long id, Long projectId, Long programId, String programName,
            BigDecimal requestedAmount, BigDecimal grantedAmount, Status status, String notes,
            Instant submittedAt, Instant decidedAt, Instant createdAt) {}
    public record StatusUpdate(@NotNull Status status,
            @DecimalMin(value = "0", inclusive = false) @Digits(integer = 9, fraction = 3)
            BigDecimal grantedAmount) {}
}

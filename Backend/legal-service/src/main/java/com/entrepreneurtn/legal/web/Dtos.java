package com.entrepreneurtn.legal.web;

import com.entrepreneurtn.legal.domain.Procedure;
import com.entrepreneurtn.legal.domain.ProcedureDocument;
import com.entrepreneurtn.legal.domain.Tracking;
import com.entrepreneurtn.legal.domain.TrackingStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;

/** DTO de l'API (le contrat est Backend/legal-service/openapi.yaml). Les entités JPA ne sortent jamais du service. */
public final class Dtos {

    private Dtos() {
    }

    public record DocumentDto(@NotBlank @Size(max = 150) String name, boolean mandatory) {
    }

    public record DocumentResponse(String name, boolean mandatory) {
        static DocumentResponse of(ProcedureDocument d) {
            return new DocumentResponse(d.getName(), d.isMandatory());
        }
    }

    public record ProcedureRequest(
            @NotBlank @Size(max = 150) String title,
            @Size(max = 2000) String description,
            @NotBlank @Size(max = 150) String authority,
            @NotBlank @Pattern(regexp = "(?i)INDIVIDUEL|SOCIETE|STARTUP",
                    message = "projectType doit être INDIVIDUEL, SOCIETE ou STARTUP") String projectType,
            @Positive Integer estimatedDays,
            @Valid List<DocumentDto> documents) {
    }

    public record ProcedureResponse(Long id, String title, String description, String authority,
                                    String projectType, Integer estimatedDays, List<DocumentResponse> documents) {
        public static ProcedureResponse of(Procedure p) {
            return new ProcedureResponse(p.getId(), p.getTitle(), p.getDescription(), p.getAuthority(),
                    p.getProjectType(), p.getEstimatedDays(),
                    p.getDocuments().stream().map(DocumentResponse::of).toList());
        }
    }

    public record TrackingRequest(@NotNull @Positive Long projectId, @NotNull @Positive Long procedureId) {
    }

    public record TrackingResponse(Long id, Long projectId, Long procedureId, TrackingStatus status,
                                   Instant startedAt, Instant completedAt) {
        public static TrackingResponse of(Tracking t) {
            return new TrackingResponse(t.getId(), t.getProjectId(), t.getProcedureId(), t.getStatus(),
                    t.getStartedAt(), t.getCompletedAt());
        }
    }

    public record TrackingStatusUpdate(@NotNull TrackingStatus status) {
    }
}

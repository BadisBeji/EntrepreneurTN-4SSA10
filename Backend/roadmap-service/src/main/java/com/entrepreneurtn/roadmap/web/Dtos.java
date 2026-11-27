package com.entrepreneurtn.roadmap.web;

import com.entrepreneurtn.roadmap.client.FinanceClient;
import com.entrepreneurtn.roadmap.domain.Project;
import com.entrepreneurtn.roadmap.domain.Step;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** DTO de l'API (le contrat est Backend/roadmap-service/openapi.yaml). Les entites JPA ne sortent jamais du service. */
public final class Dtos {

    private Dtos() {
    }

    public record ProjectRequest(@NotBlank String name, @NotBlank String sector, String region,
                                 @NotNull Project.Type projectType) {
    }

    public record ProjectResponse(Long id, String ownerId, String name, String sector, String region,
                                  Project.Type projectType, Instant createdAt) {
        public static ProjectResponse of(Project p) {
            return new ProjectResponse(p.getId(), p.getOwnerId(), p.getName(), p.getSector(), p.getRegion(),
                    p.getProjectType(), p.getCreatedAt());
        }
    }

    public record StepResponse(Long id, String title, String description, Step.Domain domain, int position,
                               Step.Status status, Long refId) {
        public static StepResponse of(Step s) {
            return new StepResponse(s.getId(), s.getTitle(), s.getDescription(), s.getDomain(), s.getPosition(),
                    s.getStatus(), s.getRefId());
        }
    }

    public record RoadmapResponse(Long id, Long projectId, int progress, List<StepResponse> steps) {
    }

    public record StepStatusUpdate(@NotNull Step.Status status) {
    }

    public record DomainProgress(int total, int done) {
    }

    /** Tableau de bord : progression par domaine + bilan financier (null si finance-service est indisponible). */
    public record DashboardResponse(ProjectResponse project, int progress, Map<Step.Domain, DomainProgress> byDomain,
                                    FinanceClient.SummaryDto finance, boolean financeAvailable) {
    }
}

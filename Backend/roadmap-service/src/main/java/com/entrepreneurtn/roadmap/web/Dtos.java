package com.entrepreneurtn.roadmap.web;

import com.entrepreneurtn.roadmap.client.FinanceClient;
import com.entrepreneurtn.roadmap.domain.Project;
import com.entrepreneurtn.roadmap.domain.Step;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** DTO de l'API (le contrat est Backend/roadmap-service/openapi.yaml). Les entites JPA ne sortent jamais du service. */
public final class Dtos {

    private Dtos() {
    }

    /** sector et activity sont libres : la feuille de route s'adapte a ce qui y est ecrit. legalForm est facultatif. */
    public record ProjectRequest(@NotBlank @Size(max = 255) String name,
                                 @NotBlank @Size(max = 255) String sector,
                                 @Size(max = 1000) String activity,
                                 @Size(max = 255) String region,
                                 @NotNull Project.Type projectType,
                                 Project.LegalForm legalForm) {
    }

    /** detectedSectors : familles reconnues dans le secteur et l'activite, sur lesquelles le plan s'appuie. */
    public record ProjectResponse(Long id, String ownerId, String name, String sector, String activity, String region,
                                  Project.Type projectType, Project.LegalForm legalForm, List<String> detectedSectors,
                                  Instant createdAt) {
        public static ProjectResponse of(Project p, List<String> detectedSectors) {
            return new ProjectResponse(p.getId(), p.getOwnerId(), p.getName(), p.getSector(), p.getActivity(),
                    p.getRegion(), p.getProjectType(), p.effectiveLegalForm(), detectedSectors, p.getCreatedAt());
        }
    }

    public record StepResponse(Long id, String code, String title, String description, Step.Domain domain,
                               Step.Phase phase, int position, Step.Status status, Long refId, List<String> details,
                               String authority, Integer estimatedDays, String infoUrl, List<String> prerequisites,
                               boolean toVerify) {
        public static StepResponse of(Step s) {
            return new StepResponse(s.getId(), s.getCode(), s.getTitle(), s.getDescription(), s.getDomain(),
                    s.getPhase(), s.getPosition(), s.getStatus(), s.getRefId(), s.getDetails(), s.getAuthority(),
                    s.getEstimatedDays(), s.getInfoUrl(), s.getPrerequisites(), s.isToVerify());
        }
    }

    public record RoadmapResponse(Long id, Long projectId, int progress, List<StepResponse> steps) {
    }

    /** Resultat d'une regeneration : ce qui a ete ajoute, retire, ou garde (statut conserve). */
    public record RegenerateResponse(RoadmapResponse roadmap, int added, int removed, int kept) {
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

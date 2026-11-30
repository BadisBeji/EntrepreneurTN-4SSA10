package com.entrepreneurtn.roadmap.service;

import com.entrepreneurtn.roadmap.client.FinanceClient;
import com.entrepreneurtn.roadmap.client.LegalClient;
import com.entrepreneurtn.roadmap.domain.ProcessedEvent;
import com.entrepreneurtn.roadmap.domain.ProcessedEventRepository;
import com.entrepreneurtn.roadmap.domain.Project;
import com.entrepreneurtn.roadmap.domain.ProjectRepository;
import com.entrepreneurtn.roadmap.domain.Step;
import com.entrepreneurtn.roadmap.domain.StepRepository;
import com.entrepreneurtn.roadmap.messaging.DomainEvent;
import com.entrepreneurtn.roadmap.web.Dtos.DashboardResponse;
import com.entrepreneurtn.roadmap.web.Dtos.DomainProgress;
import com.entrepreneurtn.roadmap.web.Dtos.ProjectRequest;
import com.entrepreneurtn.roadmap.web.Dtos.RoadmapResponse;
import com.entrepreneurtn.roadmap.web.Dtos.StepResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
public class RoadmapService {

    private static final Logger log = LoggerFactory.getLogger(RoadmapService.class);

    private final ProjectRepository projects;
    private final StepRepository steps;
    private final ProcessedEventRepository processed;
    private final LegalClient legal;
    private final FinanceClient finance;
    private final TransactionTemplate tx;

    public RoadmapService(ProjectRepository projects, StepRepository steps, ProcessedEventRepository processed,
                          LegalClient legal, FinanceClient finance, PlatformTransactionManager txManager) {
        this.projects = projects;
        this.steps = steps;
        this.processed = processed;
        this.legal = legal;
        this.finance = finance;
        this.tx = new TransactionTemplate(txManager);
    }

    // ---------------------------------------------------------------- projets

    /**
     * Cree le projet puis genere sa feuille de route : une etape LEGAL par demarche du catalogue de legal-service
     * (appel synchrone), puis des etapes FINANCE et MARKETING fixes. Si legal-service est indisponible, le projet
     * est quand meme cree (sans etapes legales) : un service tiers en panne ne bloque pas la creation.
     */
    public Project create(Caller caller, ProjectRequest request) {
        List<LegalClient.ProcedureDto> procedures = fetchProcedures(request.projectType());
        // L'appel reseau est fait AVANT la transaction : pas de transaction ouverte pendant l'attente d'un autre service.
        return tx.execute(status -> {
            Project project = projects.save(new Project(caller.id(), request.name(), request.sector(),
                    request.region(), request.projectType()));
            List<Step> generated = new ArrayList<>();
            int position = 1;
            for (LegalClient.ProcedureDto p : procedures) {
                generated.add(new Step(project, p.title(), p.description(), Step.Domain.LEGAL, position++, p.id()));
            }
            generated.add(new Step(project, "Enregistrer le capital initial",
                    "Déclarer les apports au capital dans le service finance.", Step.Domain.FINANCE, position++, null));
            generated.add(new Step(project, "Émettre la première facture",
                    "Créer puis envoyer une première facture à un client.", Step.Domain.FINANCE, position++, null));
            generated.add(new Step(project, "Lancer la première campagne marketing",
                    "Créer une campagne puis la passer à ACTIVE.", Step.Domain.MARKETING, position, null));
            steps.saveAll(generated);
            return project;
        });
    }

    private List<LegalClient.ProcedureDto> fetchProcedures(Project.Type type) {
        try {
            List<LegalClient.ProcedureDto> result = legal.procedures(type.name());
            return result == null ? List.of() : result;
        } catch (RuntimeException e) {
            log.warn("legal-service indisponible : feuille de route créée sans étapes légales ({})", e.getMessage());
            return List.of();
        }
    }

    @Transactional(readOnly = true)
    public List<Project> mine(Caller caller) {
        return projects.findByOwnerIdOrderByCreatedAtDesc(caller.id());
    }

    @Transactional(readOnly = true)
    public Project get(Caller caller, Long projectId) {
        return accessible(caller, projectId);
    }

    // ---------------------------------------------------------------- feuille de route

    @Transactional(readOnly = true)
    public RoadmapResponse roadmap(Caller caller, Long projectId) {
        accessible(caller, projectId);
        List<Step> all = steps.findByProjectIdOrderByPosition(projectId);
        return new RoadmapResponse(projectId, projectId, progress(all), all.stream().map(StepResponse::of).toList());
    }

    @Transactional(readOnly = true)
    public List<StepResponse> steps(Caller caller, Long projectId, Step.Status status) {
        accessible(caller, projectId);
        List<Step> list = status == null
                ? steps.findByProjectIdOrderByPosition(projectId)
                : steps.findByProjectIdAndStatusOrderByPosition(projectId, status);
        return list.stream().map(StepResponse::of).toList();
    }

    @Transactional
    public StepResponse updateStatus(Caller caller, Long stepId, Step.Status status) {
        Step step = steps.findById(stepId).orElseThrow(() -> notFound("Étape " + stepId));
        accessible(caller, step.getProject().getId());
        step.setStatus(status);
        return StepResponse.of(step);
    }

    /** Tableau de bord : progression par domaine (local) + bilan financier (appel synchrone, optionnel). */
    public DashboardResponse dashboard(Caller caller, Long projectId) {
        Project project = get(caller, projectId);
        List<Step> all = tx.execute(s -> steps.findByProjectIdOrderByPosition(projectId));
        Map<Step.Domain, DomainProgress> byDomain = new EnumMap<>(Step.Domain.class);
        for (Step.Domain d : Step.Domain.values()) {
            List<Step> inDomain = all.stream().filter(s -> s.getDomain() == d).toList();
            byDomain.put(d, new DomainProgress(inDomain.size(),
                    (int) inDomain.stream().filter(s -> s.getStatus() == Step.Status.DONE).count()));
        }
        FinanceClient.SummaryDto summary = null;
        try {
            summary = finance.summary(projectId);
        } catch (RuntimeException e) {
            log.warn("finance-service indisponible : tableau de bord sans bilan ({})", e.getMessage());
        }
        return new DashboardResponse(com.entrepreneurtn.roadmap.web.Dtos.ProjectResponse.of(project), progress(all),
                byDomain, summary, summary != null);
    }

    static int progress(List<Step> all) {
        if (all.isEmpty()) {
            return 0;
        }
        long done = all.stream().filter(s -> s.getStatus() == Step.Status.DONE).count();
        return (int) Math.round(done * 100.0 / all.size());
    }

    // ---------------------------------------------------------------- evenements (asynchrone)

    /**
     * Reaction aux evenements des autres services. Idempotent (identifiant d'evenement memorise) et tolerant :
     * un message mal forme est ignore et journalise, jamais relance en boucle.
     */
    @Transactional
    public void handleEvent(DomainEvent event) {
        if (event.id() == null || event.data() == null) {
            log.warn("Événement ignoré (id ou data absent) : {}", event);
            return;
        }
        if (processed.existsById(event.id())) {
            log.info("Événement {} déjà traité : ignoré", event.id());
            return;
        }
        Long projectId = asLong(event.data().get("projectId"));
        if (projectId == null || !projects.existsById(projectId)) {
            log.warn("Événement {} ignoré : projet inconnu ({})", event.type(), projectId);
            processed.save(new ProcessedEvent(event.id()));
            return;
        }
        switch (event.type()) {
            case "ProcedureCompleted" -> {
                Long procedureId = asLong(event.data().get("procedureId"));
                steps.findFirstByProjectIdAndDomainAndRefId(projectId, Step.Domain.LEGAL, procedureId)
                        .ifPresentOrElse(s -> s.setStatus(Step.Status.DONE),
                                () -> log.warn("Aucune étape LEGAL pour la démarche {} du projet {}", procedureId, projectId));
            }
            case "InvoiceIssued" -> completeNext(projectId, Step.Domain.FINANCE);
            case "CampaignLaunched" -> completeNext(projectId, Step.Domain.MARKETING);
            default -> log.info("Type d'événement non géré par roadmap-service : {}", event.type());
        }
        processed.save(new ProcessedEvent(event.id()));
    }

    private void completeNext(Long projectId, Step.Domain domain) {
        steps.findFirstByProjectIdAndDomainAndStatusNotOrderByPosition(projectId, domain, Step.Status.DONE)
                .ifPresentOrElse(s -> s.setStatus(Step.Status.DONE),
                        () -> log.info("Toutes les étapes {} du projet {} sont déjà terminées", domain, projectId));
    }

    private static Long asLong(Object value) {
        if (value instanceof Number n) {
            return n.longValue();
        }
        if (value instanceof String s) {
            try {
                return Long.valueOf(s);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- acces

    /** Le projet doit appartenir a l'appelant, sauf ADMIN. 404 si inconnu, 403 si ce n'est pas le sien. */
    private Project accessible(Caller caller, Long projectId) {
        Project project = projects.findById(projectId).orElseThrow(() -> notFound("Projet " + projectId));
        if (!caller.admin() && !project.getOwnerId().equals(caller.id())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Ce projet ne vous appartient pas");
        }
        return project;
    }

    private static ResponseStatusException notFound(String what) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, what + " introuvable");
    }
}

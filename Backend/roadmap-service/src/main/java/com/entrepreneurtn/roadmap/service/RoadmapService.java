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
import com.entrepreneurtn.roadmap.messaging.EventPublisher.ProjectDeletedEvent;
import com.entrepreneurtn.roadmap.service.plan.RoadmapPlanner;
import com.entrepreneurtn.roadmap.service.plan.RoadmapPlanner.PlanRequest;
import com.entrepreneurtn.roadmap.service.plan.StepTemplate;
import com.entrepreneurtn.roadmap.web.Dtos.DashboardResponse;
import com.entrepreneurtn.roadmap.web.Dtos.DomainProgress;
import com.entrepreneurtn.roadmap.web.Dtos.ProjectRequest;
import com.entrepreneurtn.roadmap.web.Dtos.ProjectResponse;
import com.entrepreneurtn.roadmap.web.Dtos.RegenerateResponse;
import com.entrepreneurtn.roadmap.web.Dtos.RoadmapResponse;
import com.entrepreneurtn.roadmap.web.Dtos.StepResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class RoadmapService {

    private static final Logger log = LoggerFactory.getLogger(RoadmapService.class);

    private final ProjectRepository projects;
    private final StepRepository steps;
    private final ProcessedEventRepository processed;
    private final LegalClient legal;
    private final FinanceClient finance;
    private final RoadmapPlanner planner;
    private final ApplicationEventPublisher events;
    private final TransactionTemplate tx;

    public RoadmapService(ProjectRepository projects, StepRepository steps, ProcessedEventRepository processed,
                          LegalClient legal, FinanceClient finance, RoadmapPlanner planner,
                          ApplicationEventPublisher events, PlatformTransactionManager txManager) {
        this.projects = projects;
        this.steps = steps;
        this.processed = processed;
        this.legal = legal;
        this.finance = finance;
        this.planner = planner;
        this.events = events;
        this.tx = new TransactionTemplate(txManager);
    }

    // ---------------------------------------------------------------- projets (CRUD)

    /**
     * Cree le projet puis sa feuille de route (forme juridique, secteur et activite). Le catalogue de legal-service
     * est lu AVANT la transaction (appel synchrone) ; s'il est indisponible, le plan est cree sans lui.
     */
    public Project create(Caller caller, ProjectRequest request) {
        Project.LegalForm form = checkLegalForm(request);
        List<LegalClient.ProcedureDto> catalogue = fetchProcedures(request.projectType());
        return tx.execute(status -> {
            Project project = projects.save(new Project(caller.id(), request.name().trim(), request.sector().trim(),
                    trimToNull(request.activity()), trimToNull(request.region()), request.projectType(), form));
            int position = 1;
            for (StepTemplate template : planner.plan(planRequest(project), catalogue)) {
                Step step = new Step(project, template.title(), template.description(), template.domain(), position, null);
                apply(step, template, position++);
                steps.save(step);
            }
            return project;
        });
    }

    /** Modifie les informations du projet. La feuille de route n'est pas touchee : voir regenerate(). */
    @Transactional
    public Project update(Caller caller, Long projectId, ProjectRequest request) {
        Project project = accessible(caller, projectId);
        Project.LegalForm form = checkLegalForm(request);
        project.update(request.name().trim(), request.sector().trim(), trimToNull(request.activity()),
                trimToNull(request.region()), request.projectType(), form);
        return project;
    }

    /** Supprime le projet et ses etapes, puis publie ProjectDeleted (apres validation) pour les autres services. */
    @Transactional
    public void delete(Caller caller, Long projectId) {
        Project project = accessible(caller, projectId);
        steps.deleteByProjectId(projectId);
        projects.delete(project);
        events.publishEvent(new ProjectDeletedEvent(projectId, project.getOwnerId()));
    }

    @Transactional(readOnly = true)
    public List<Project> mine(Caller caller) {
        return projects.findByOwnerIdOrderByCreatedAtDesc(caller.id());
    }

    @Transactional(readOnly = true)
    public Project get(Caller caller, Long projectId) {
        return accessible(caller, projectId);
    }

    public ProjectResponse toResponse(Project p) {
        return ProjectResponse.of(p, planner.detectedSectors(p.getName(), p.getSector(), p.getActivity()));
    }

    // ---------------------------------------------------------------- feuille de route

    @Transactional(readOnly = true)
    public RoadmapResponse roadmap(Caller caller, Long projectId) {
        accessible(caller, projectId);
        return roadmapOf(projectId);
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

    /**
     * Recalcule le plan apres une modification du projet (secteur, activite, forme juridique...).
     * Etapes du nouveau plan deja presentes (meme code) : contenu mis a jour, STATUT CONSERVE.
     * Etapes nouvelles : ajoutees « A faire ». Etapes disparues : retirees si « A faire », gardees si commencees.
     */
    public RegenerateResponse regenerate(Caller caller, Long projectId) {
        Project project = tx.execute(s -> accessible(caller, projectId));
        List<LegalClient.ProcedureDto> catalogue = fetchProcedures(project.getProjectType());
        return tx.execute(status -> {
            Project fresh = projects.findById(projectId).orElseThrow(() -> notFound("Projet " + projectId));
            List<StepTemplate> plan = planner.plan(planRequest(fresh), catalogue);
            Map<String, Step> existing = new HashMap<>();
            List<Step> orphans = new ArrayList<>();
            for (Step step : steps.findByProjectIdOrderByPosition(projectId)) {
                if (step.getCode() == null || existing.putIfAbsent(step.getCode(), step) != null) {
                    orphans.add(step);
                }
            }
            int added = 0, kept = 0, removed = 0, position = 1;
            for (StepTemplate template : plan) {
                Step step = existing.remove(template.code());
                if (step == null) {
                    step = new Step(fresh, template.title(), template.description(), template.domain(), position, null);
                    added++;
                } else {
                    kept++;
                }
                apply(step, template, position++);
                steps.save(step);
            }
            orphans.addAll(existing.values());
            for (Step old : orphans) {
                if (old.getStatus() == Step.Status.TODO) {
                    steps.delete(old);
                    removed++;
                } else {
                    kept++;   // commencee ou terminee : on ne jette pas le travail de l'utilisateur
                }
            }
            steps.flush();
            return new RegenerateResponse(roadmapOf(projectId), added, removed, kept);
        });
    }

    /** Tableau de bord : progression par domaine (local) + bilan financier (appel synchrone, optionnel). */
    public DashboardResponse dashboard(Caller caller, Long projectId) {
        Project project = tx.execute(s -> accessible(caller, projectId));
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
        return new DashboardResponse(toResponse(project), progress(all), byDomain, summary, summary != null);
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
     * Reaction aux evenements des autres services. Idempotent (identifiant memorise) et tolerant : un message mal
     * forme est ignore et journalise, jamais relance en boucle.
     * ProcedureCompleted : etape liee a la demarche (refId). InvoiceIssued et CampaignLaunched : etapes
     * « premiere facture » et « premiere campagne » (codes du plan), sinon l'ancien comportement.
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
            case "InvoiceIssued" -> complete(projectId, RoadmapPlanner.FIRST_INVOICE, Step.Domain.FINANCE);
            case "CampaignLaunched" -> complete(projectId, RoadmapPlanner.FIRST_CAMPAIGN, Step.Domain.MARKETING);
            default -> log.info("Type d'événement non géré par roadmap-service : {}", event.type());
        }
        processed.save(new ProcessedEvent(event.id()));
    }

    private void complete(Long projectId, String code, Step.Domain legacyDomain) {
        Optional<Step> step = steps.findFirstByProjectIdAndCode(projectId, code)
                .or(() -> steps.findFirstByProjectIdAndDomainAndStatusNotOrderByPosition(projectId, legacyDomain, Step.Status.DONE)
                        .filter(s -> s.getCode() == null));
        step.ifPresentOrElse(s -> s.setStatus(Step.Status.DONE),
                () -> log.info("Aucune étape « {} » à terminer pour le projet {}", code, projectId));
    }

    // ---------------------------------------------------------------- outils

    private static void apply(Step step, StepTemplate t, int position) {
        step.applyPlan(t.code(), t.phase(), t.title(), t.description(), t.domain(), position, t.refId(), t.details(),
                t.authority(), t.estimatedDays(), t.infoUrl(), t.prerequisites(), t.toVerify());
    }

    private RoadmapResponse roadmapOf(Long projectId) {
        List<Step> all = steps.findByProjectIdOrderByPosition(projectId);
        return new RoadmapResponse(projectId, projectId, progress(all), all.stream().map(StepResponse::of).toList());
    }

    private static PlanRequest planRequest(Project p) {
        return new PlanRequest(p.getProjectType(), p.effectiveLegalForm(), p.getName(), p.getSector(), p.getActivity(),
                p.getRegion());
    }

    /** 400 si la forme juridique ne correspond pas au type (ex. SARL pour une activite individuelle). */
    private static Project.LegalForm checkLegalForm(ProjectRequest request) {
        Project.LegalForm form = request.legalForm();
        if (form != null && !form.allowedFor(request.projectType())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, request.projectType() == Project.Type.INDIVIDUEL
                    ? "Pour une activité individuelle, choisissez auto-entrepreneur ou entreprise individuelle."
                    : "Pour une société ou une startup, choisissez SUARL ou SARL.");
        }
        return form;
    }

    private List<LegalClient.ProcedureDto> fetchProcedures(Project.Type type) {
        try {
            List<LegalClient.ProcedureDto> result = legal.procedures(type.name());
            return result == null ? List.of() : result;
        } catch (RuntimeException e) {
            log.warn("legal-service indisponible : feuille de route créée sans le catalogue ({})", e.getMessage());
            return List.of();
        }
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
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

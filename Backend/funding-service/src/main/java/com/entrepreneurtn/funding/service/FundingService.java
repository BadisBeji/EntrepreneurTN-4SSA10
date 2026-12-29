package com.entrepreneurtn.funding.service;

import com.entrepreneurtn.funding.client.RoadmapClient;
import com.entrepreneurtn.funding.domain.*;
import com.entrepreneurtn.funding.domain.Types.*;
import com.entrepreneurtn.funding.messaging.DomainEvent;
import com.entrepreneurtn.funding.messaging.EventPublisher.FundingGrantedEvent;
import com.entrepreneurtn.funding.web.Dtos.*;
import feign.FeignException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.util.*;

@Service
public class FundingService {
    private static final Set<Status> OPEN = Set.of(Status.DRAFT, Status.SUBMITTED);
    private static final Map<Status, Set<Status>> TRANSITIONS = Map.of(
            Status.DRAFT, Set.of(Status.SUBMITTED, Status.WITHDRAWN),
            Status.SUBMITTED, Set.of(Status.ACCEPTED, Status.REJECTED, Status.WITHDRAWN));
    private final ProgramRepository programs;
    private final ApplicationRepository applications;
    private final ProcessedEventRepository processed;
    private final RoadmapClient roadmap;
    private final ApplicationEventPublisher events;

    public FundingService(ProgramRepository programs, ApplicationRepository applications,
                          ProcessedEventRepository processed, RoadmapClient roadmap, ApplicationEventPublisher events) {
        this.programs = programs; this.applications = applications; this.processed = processed;
        this.roadmap = roadmap; this.events = events;
    }
    @Transactional(readOnly = true)
    public List<ProgramResponse> listPrograms(ProjectType type, Kind kind) {
        var list = kind == null ? programs.findByActiveTrue() : programs.findByActiveTrueAndKind(kind);
        return list.stream().filter(p -> type == null || p.types().contains(type))
                .map(this::programResponse).toList();
    }
    @Transactional(readOnly = true)
    public ProgramResponse getProgram(Long id) { return programResponse(requireProgram(id)); }

    @Transactional
    public ProgramResponse createProgram(ProgramRequest r) {
        if (r.minAmount() != null && r.maxAmount() != null && r.minAmount().compareTo(r.maxAmount()) > 0)
            throw error(HttpStatus.BAD_REQUEST, "Le montant minimum dépasse le maximum");
        if (r.infoUrl() != null && !r.infoUrl().isBlank() && !r.infoUrl().matches("https?://[^\\s]+"))
            throw error(HttpStatus.BAD_REQUEST, "Le lien doit utiliser HTTP ou HTTPS");
        var p = new FundingProgram();
        p.name = r.name(); p.organization = r.organization(); p.kind = r.kind();
        p.minAmount = r.minAmount(); p.maxAmount = r.maxAmount();
        p.setTypes(Set.copyOf(r.eligibleProjectTypes()));
        p.description = r.description(); p.infoUrl = r.infoUrl();
        return programResponse(programs.save(p));
    }
    @Transactional(readOnly = true)
    public List<EligibilityResponse> eligibility(Long projectId) {
        var type = projectType(requireProject(projectId));
        return programs.findByActiveTrue().stream().filter(p -> p.types().contains(type))
                .map(p -> new EligibilityResponse(programResponse(p), switch (type) {
                    case INDIVIDUEL -> "Ouvert aux projets individuels";
                    case SOCIETE -> "Ouvert aux sociétés";
                    case STARTUP -> "Ouvert aux startups";
                }, applications.existsByProjectIdAndProgramIdAndStatusIn(projectId, p.id, OPEN))).toList();
    }
    @Transactional
    public ApplicationResponse createApplication(ApplicationRequest r, String owner) {
        var program = programs.lockById(r.programId()).filter(p -> p.active)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Programme introuvable"));
        var project = requireProject(r.projectId());
        if (!owner.equals(project.ownerId()))
            throw error(HttpStatus.NOT_FOUND, "Projet " + r.projectId() + " introuvable");
        var type = projectType(project);
        if (!program.types().contains(type))
            throw error(HttpStatus.BAD_REQUEST, "Ce programme ne correspond pas au type de projet");
        var amount = r.requestedAmount();
        if ((program.minAmount != null && amount.compareTo(program.minAmount) < 0)
                || (program.maxAmount != null && amount.compareTo(program.maxAmount) > 0))
            throw error(HttpStatus.BAD_REQUEST, "Montant hors des limites du programme");
        if (applications.existsByProjectIdAndProgramIdAndStatusIn(r.projectId(), program.id, OPEN))
            throw error(HttpStatus.CONFLICT, "Une candidature est déjà en cours pour ce programme");
        var app = new FundingApplication();
        app.projectId = r.projectId(); app.ownerId = owner; app.program = program;
        app.requestedAmount = amount; app.notes = r.notes();
        return applicationResponse(applications.save(app));
    }
    @Transactional(readOnly = true)
    public List<ApplicationResponse> listApplications(Long projectId, String owner, Status status) {
        requireProject(projectId);
        var list = status == null ? applications.findByProjectIdAndOwnerId(projectId, owner)
                : applications.findByProjectIdAndOwnerIdAndStatus(projectId, owner, status);
        return list.stream().map(this::applicationResponse).toList();
    }
    @Transactional(readOnly = true)
    public ApplicationResponse getApplication(Long id, String owner, boolean admin) {
        return applicationResponse(requireApplication(id, owner, admin));
    }
    @Transactional
    public ApplicationResponse updateStatus(Long id, String owner, boolean admin, StatusUpdate r) {
        var app = requireApplication(id, owner, admin);
        if (!TRANSITIONS.getOrDefault(app.status, Set.of()).contains(r.status()))
            throw error(HttpStatus.CONFLICT, "Transition de statut interdite");
        if (r.status() == Status.ACCEPTED) {
            var amount = r.grantedAmount();
            if (amount == null || amount.signum() <= 0 || amount.compareTo(app.requestedAmount) > 0)
                throw error(HttpStatus.BAD_REQUEST, "Le montant accordé doit être positif et inférieur ou égal au montant demandé");
            app.grantedAmount = amount;
        }
        app.status = r.status();
        Instant now = Instant.now();
        if (app.status == Status.SUBMITTED) app.submittedAt = now;
        if (app.status == Status.ACCEPTED || app.status == Status.REJECTED) app.decidedAt = now;
        if (app.status == Status.ACCEPTED)
            events.publishEvent(new FundingGrantedEvent(app.projectId, app.id, app.program.getId(), app.grantedAmount, now));
        return applicationResponse(app);
    }
    @Transactional
    public void handleEvent(DomainEvent event) {
        if (!"ProjectDeleted".equals(event.type()) || processed.existsById(event.id())) return;
        Object raw = event.data().get("projectId");
        if (!(raw instanceof Number number)) throw new IllegalArgumentException("projectId manquant");
        applications.deleteForProject(number.longValue());
        processed.save(new ProcessedEvent(event.id()));
    }
    private RoadmapClient.ProjectDto requireProject(Long id) {
        try { return roadmap.project(id); }
        catch (FeignException.NotFound | FeignException.Forbidden e) {
            throw error(HttpStatus.NOT_FOUND, "Projet " + id + " introuvable");
        } catch (FeignException e) {
            throw error(HttpStatus.SERVICE_UNAVAILABLE, "roadmap-service indisponible : réessayez dans un instant");
        }
    }
    private ProjectType projectType(RoadmapClient.ProjectDto project) {
        try { return ProjectType.valueOf(project.projectType()); }
        catch (RuntimeException e) { throw error(HttpStatus.SERVICE_UNAVAILABLE, "Type de projet inconnu"); }
    }
    private FundingProgram requireProgram(Long id) {
        return programs.findById(id).filter(p -> p.active)
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Programme introuvable"));
    }
    private FundingApplication requireApplication(Long id, String owner, boolean admin) {
        return applications.findById(id).filter(a -> admin || a.ownerId.equals(owner))
                .orElseThrow(() -> error(HttpStatus.NOT_FOUND, "Candidature introuvable"));
    }
    private ProgramResponse programResponse(FundingProgram p) {
        return new ProgramResponse(p.id, p.name, p.organization, p.kind, p.minAmount, p.maxAmount,
                p.types(), p.description, p.infoUrl, p.toVerify);
    }
    private ApplicationResponse applicationResponse(FundingApplication a) {
        return new ApplicationResponse(a.id, a.projectId, a.program.getId(), a.program.getName(), a.requestedAmount,
                a.grantedAmount, a.status, a.notes, a.submittedAt, a.decidedAt, a.createdAt);
    }
    private ResponseStatusException error(HttpStatus status, String detail) {
        return new ResponseStatusException(status, detail);
    }
}

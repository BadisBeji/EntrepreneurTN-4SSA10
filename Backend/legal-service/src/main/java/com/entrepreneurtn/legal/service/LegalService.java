package com.entrepreneurtn.legal.service;

import com.entrepreneurtn.legal.client.RoadmapClient;
import com.entrepreneurtn.legal.domain.Procedure;
import com.entrepreneurtn.legal.domain.ProcedureDocument;
import com.entrepreneurtn.legal.domain.ProcedureRepository;
import com.entrepreneurtn.legal.domain.Tracking;
import com.entrepreneurtn.legal.domain.TrackingRepository;
import com.entrepreneurtn.legal.domain.TrackingStatus;
import com.entrepreneurtn.legal.messaging.DomainEvent;
import com.entrepreneurtn.legal.messaging.EventPublisher;
import com.entrepreneurtn.legal.web.Dtos.DocumentDto;
import com.entrepreneurtn.legal.web.Dtos.ProcedureRequest;
import com.entrepreneurtn.legal.web.Dtos.ProcedureResponse;
import com.entrepreneurtn.legal.web.Dtos.TrackingRequest;
import com.entrepreneurtn.legal.web.Dtos.TrackingResponse;
import feign.FeignException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class LegalService {

    private final ProcedureRepository procedures;
    private final TrackingRepository trackings;
    private final RoadmapClient roadmap;
    private final EventPublisher publisher;
    private final TransactionTemplate tx;

    public LegalService(ProcedureRepository procedures, TrackingRepository trackings, RoadmapClient roadmap,
                        EventPublisher publisher, PlatformTransactionManager txManager) {
        this.procedures = procedures;
        this.trackings = trackings;
        this.roadmap = roadmap;
        this.publisher = publisher;
        this.tx = new TransactionTemplate(txManager);
    }

    // ---------------------------------------------------------------- catalogue

    /** Catalogue complet, ou filtré par type de projet (INDIVIDUEL, SOCIETE, STARTUP). */
    @Transactional(readOnly = true)
    public List<ProcedureResponse> catalogue(String projectType) {
        List<Procedure> found = projectType == null || projectType.isBlank()
                ? procedures.findAllByOrderByTitleAsc()
                : procedures.findByProjectTypeIgnoreCaseOrderByTitleAsc(projectType.trim());
        return found.stream().map(ProcedureResponse::of).toList();
    }

    /** Démarche et ses documents requis. */
    @Transactional(readOnly = true)
    public ProcedureResponse getProcedure(Long id) {
        return ProcedureResponse.of(procedure(id));
    }

    /** Ajout au catalogue (ADMIN). 409 si la même démarche existe déjà pour ce type de projet. */
    @Transactional
    public ProcedureResponse createProcedure(ProcedureRequest request) {
        String projectType = request.projectType().trim().toUpperCase(Locale.ROOT);
        String title = request.title().trim();
        if (procedures.existsByTitleIgnoreCaseAndProjectTypeIgnoreCase(title, projectType)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La démarche « " + title + " » existe déjà pour le type " + projectType);
        }
        Procedure procedure = new Procedure(title, trimToNull(request.description()),
                request.authority().trim(), projectType, request.estimatedDays());
        if (request.documents() != null) {
            for (DocumentDto document : request.documents()) {
                procedure.addDocument(new ProcedureDocument(document.name().trim(), document.mandatory()));
            }
        }
        return ProcedureResponse.of(procedures.save(procedure));
    }

    // ---------------------------------------------------------------- suivi

    /**
     * Commence le suivi d'une démarche pour un projet. Le propriétaire est le sujet du JWT.
     * L'accès au projet est d'abord vérifié auprès de roadmap-service (le jeton de l'appelant est propagé) :
     * 404 si le projet n'existe pas ou appartient à quelqu'un d'autre, 503 si roadmap est indisponible.
     * 404 si la démarche n'existe pas, 409 si ce couple (projet, démarche) est déjà suivi.
     */
    @Transactional
    public TrackingResponse startTracking(Caller caller, TrackingRequest request) {
        requireProject(request.projectId());
        Procedure procedure = procedure(request.procedureId());
        if (trackings.existsByProjectIdAndProcedureId(request.projectId(), procedure.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La démarche " + procedure.getId() + " est déjà suivie pour le projet " + request.projectId());
        }
        Tracking tracking = trackings.save(new Tracking(request.projectId(), procedure.getId(), caller.id()));
        return TrackingResponse.of(tracking);
    }

    /** Suivis d'un projet, après vérification de l'accès au projet auprès de roadmap-service. */
    @Transactional(readOnly = true)
    public List<TrackingResponse> listTrackings(Long projectId) {
        requireProject(projectId);
        return trackings.findByProjectIdOrderByIdAsc(projectId).stream().map(TrackingResponse::of).toList();
    }

    /**
     * Change le statut d'un suivi. Le passage à COMPLETED publie ProcedureCompleted, mais seulement
     * APRÈS le commit : un abonné ne doit jamais recevoir un événement dont les données n'existent pas encore.
     */
    public TrackingResponse updateStatus(Caller caller, Long trackingId, TrackingStatus status) {
        Tracking[] holder = new Tracking[1];
        boolean[] justCompleted = new boolean[1];
        tx.executeWithoutResult(s -> {
            Tracking tracking = trackings.findById(trackingId)
                    .orElseThrow(() -> notFound("Suivi " + trackingId));
            if (!caller.admin() && !tracking.getOwnerId().equals(caller.id())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Ce suivi ne vous appartient pas");
            }
            justCompleted[0] = tracking.changeStatus(status);
            holder[0] = tracking;
        });
        Tracking tracking = holder[0];
        if (justCompleted[0]) {
            publisher.publishSafely(DomainEvent.of(EventPublisher.PROCEDURE_COMPLETED, "legal-service", Map.of(
                    "projectId", tracking.getProjectId(),
                    "procedureId", tracking.getProcedureId(),
                    "completedAt", tracking.getCompletedAt().toString())));
        }
        return TrackingResponse.of(tracking);
    }

    /**
     * Supprime les suivis d'un projet quand roadmap-service publie ProjectDeleted.
     * Idempotent : un même événement reçu deux fois ne change rien après la première suppression.
     */
    @Transactional
    public int deleteProjectData(Long projectId) {
        return trackings.deleteByProjectId(projectId);
    }

    // ---------------------------------------------------------------- outils

    /**
     * Demande à roadmap-service si le projet est accessible avec le jeton de l'appelant.
     * 404 aussi bien pour un projet absent que pour celui d'un autre utilisateur : on ne révèle pas son existence.
     */
    private void requireProject(Long projectId) {
        try {
            roadmap.requireProject(projectId);
        } catch (FeignException.NotFound | FeignException.Forbidden ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Projet introuvable.");
        } catch (FeignException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "roadmap-service indisponible.", ex);
        }
    }

    private Procedure procedure(Long id) {
        return procedures.findById(id).orElseThrow(() -> notFound("Démarche " + id));
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static ResponseStatusException notFound(String what) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, what + " introuvable");
    }
}

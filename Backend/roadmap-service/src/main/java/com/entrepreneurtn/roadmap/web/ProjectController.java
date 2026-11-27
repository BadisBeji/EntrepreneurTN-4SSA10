package com.entrepreneurtn.roadmap.web;

import com.entrepreneurtn.roadmap.domain.Project;
import com.entrepreneurtn.roadmap.domain.Step;
import com.entrepreneurtn.roadmap.service.Caller;
import com.entrepreneurtn.roadmap.service.RoadmapService;
import com.entrepreneurtn.roadmap.web.Dtos.DashboardResponse;
import com.entrepreneurtn.roadmap.web.Dtos.ProjectRequest;
import com.entrepreneurtn.roadmap.web.Dtos.ProjectResponse;
import com.entrepreneurtn.roadmap.web.Dtos.RoadmapResponse;
import com.entrepreneurtn.roadmap.web.Dtos.StepResponse;
import com.entrepreneurtn.roadmap.web.Dtos.StepStatusUpdate;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api")
@Tag(name = "roadmap", description = "Projets, feuille de route, étapes et progression")
public class ProjectController {

    private final RoadmapService service;

    public ProjectController(RoadmapService service) {
        this.service = service;
    }

    @Operation(summary = "Créer un projet et générer sa feuille de route (appel synchrone à legal-service)")
    @PostMapping("/projects")
    public ResponseEntity<ProjectResponse> create(@Valid @RequestBody ProjectRequest request, Authentication auth) {
        Project project = service.create(Caller.from(auth), request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(project.getId()).toUri();
        return ResponseEntity.created(location).body(ProjectResponse.of(project));
    }

    @Operation(summary = "Mes projets")
    @GetMapping("/projects")
    public List<ProjectResponse> mine(Authentication auth) {
        return service.mine(Caller.from(auth)).stream().map(ProjectResponse::of).toList();
    }

    @Operation(summary = "Consulter un projet")
    @GetMapping("/projects/{id}")
    public ProjectResponse get(@PathVariable Long id, Authentication auth) {
        return ProjectResponse.of(service.get(Caller.from(auth), id));
    }

    @Operation(summary = "Feuille de route d'un projet et progression")
    @GetMapping("/projects/{id}/roadmap")
    public RoadmapResponse roadmap(@PathVariable Long id, Authentication auth) {
        return service.roadmap(Caller.from(auth), id);
    }

    @Operation(summary = "Étapes d'un projet, filtrables par statut")
    @GetMapping("/projects/{id}/steps")
    public List<StepResponse> steps(@PathVariable Long id, @RequestParam(required = false) Step.Status status,
                                    Authentication auth) {
        return service.steps(Caller.from(auth), id, status);
    }

    @Operation(summary = "Tableau de bord : progression par domaine + bilan financier (appel synchrone à finance-service)")
    @GetMapping("/projects/{id}/dashboard")
    public DashboardResponse dashboard(@PathVariable Long id, Authentication auth) {
        return service.dashboard(Caller.from(auth), id);
    }

    @Operation(summary = "Changer le statut d'une étape")
    @PatchMapping("/steps/{id}/status")
    public StepResponse updateStatus(@PathVariable Long id, @Valid @RequestBody StepStatusUpdate body, Authentication auth) {
        return service.updateStatus(Caller.from(auth), id, body.status());
    }
}

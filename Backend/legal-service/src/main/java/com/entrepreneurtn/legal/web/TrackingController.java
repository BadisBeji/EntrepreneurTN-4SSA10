package com.entrepreneurtn.legal.web;

import com.entrepreneurtn.legal.service.Caller;
import com.entrepreneurtn.legal.service.LegalService;
import com.entrepreneurtn.legal.web.Dtos.TrackingRequest;
import com.entrepreneurtn.legal.web.Dtos.TrackingResponse;
import com.entrepreneurtn.legal.web.Dtos.TrackingStatusUpdate;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/trackings")
@Tag(name = "trackings", description = "Suivi des démarches par projet")
public class TrackingController {

    private final LegalService service;

    public TrackingController(LegalService service) {
        this.service = service;
    }

    @Operation(summary = "Lister les suivis d'un projet")
    @GetMapping
    public List<TrackingResponse> list(@RequestParam("projectId") Long projectId) {
        return service.listTrackings(projectId);
    }

    @Operation(summary = "Commencer le suivi d'une démarche pour un projet")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TrackingResponse start(@Valid @RequestBody TrackingRequest request, Authentication auth) {
        return service.startTracking(Caller.from(auth), request);
    }

    @Operation(summary = "Changer le statut d'un suivi (COMPLETED publie ProcedureCompleted)")
    @PatchMapping("/{id}/status")
    public ResponseEntity<TrackingResponse> updateStatus(@PathVariable Long id,
                                                         @Valid @RequestBody TrackingStatusUpdate body,
                                                         Authentication auth) {
        return ResponseEntity.ok(service.updateStatus(Caller.from(auth), id, body.status()));
    }
}

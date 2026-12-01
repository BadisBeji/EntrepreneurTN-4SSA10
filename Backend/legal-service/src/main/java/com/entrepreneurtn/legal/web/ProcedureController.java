package com.entrepreneurtn.legal.web;

import com.entrepreneurtn.legal.service.LegalService;
import com.entrepreneurtn.legal.web.Dtos.ProcedureRequest;
import com.entrepreneurtn.legal.web.Dtos.ProcedureResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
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
@RequestMapping("/api/procedures")
@Tag(name = "procedures", description = "Catalogue des démarches légales et documents requis")
public class ProcedureController {

    private final LegalService service;

    public ProcedureController(LegalService service) {
        this.service = service;
    }

    @Operation(summary = "Lister les démarches, filtrables par type de projet")
    @GetMapping
    public List<ProcedureResponse> list(@RequestParam(required = false) String projectType) {
        return service.catalogue(projectType);
    }

    @Operation(summary = "Consulter une démarche et ses documents requis")
    @GetMapping("/{id}")
    public ProcedureResponse get(@PathVariable Long id) {
        return service.getProcedure(id);
    }

    @Operation(summary = "Ajouter une démarche au catalogue (ADMIN)")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    public ResponseEntity<ProcedureResponse> create(@Valid @RequestBody ProcedureRequest request) {
        ProcedureResponse created = service.createProcedure(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }
}

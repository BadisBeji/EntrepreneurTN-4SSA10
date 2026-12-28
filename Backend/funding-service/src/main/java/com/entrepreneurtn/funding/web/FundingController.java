package com.entrepreneurtn.funding.web;

import com.entrepreneurtn.funding.domain.Types.*;
import com.entrepreneurtn.funding.service.FundingService;
import com.entrepreneurtn.funding.web.Dtos.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api")
public class FundingController {
    private final FundingService service;
    public FundingController(FundingService service) { this.service = service; }

    @GetMapping("/funding-programs")
    public List<ProgramResponse> programs(@RequestParam(required = false) ProjectType projectType,
                                          @RequestParam(required = false) Kind kind) {
        return service.listPrograms(projectType, kind);
    }
    @GetMapping("/funding-programs/{id}")
    public ProgramResponse program(@PathVariable Long id) { return service.getProgram(id); }

    @PostMapping("/funding-programs") @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public ProgramResponse createProgram(@Valid @RequestBody ProgramRequest request) {
        return service.createProgram(request);
    }
    @GetMapping("/projects/{id}/funding-eligibility")
    public List<EligibilityResponse> eligibility(@PathVariable Long id) { return service.eligibility(id); }

    @PostMapping("/funding-applications") @ResponseStatus(HttpStatus.CREATED)
    public ApplicationResponse create(@Valid @RequestBody ApplicationRequest request, @AuthenticationPrincipal Jwt jwt) {
        return service.createApplication(request, jwt.getSubject());
    }
    @GetMapping("/projects/{id}/funding-applications")
    public List<ApplicationResponse> list(@PathVariable Long id, @RequestParam(required = false) Status status,
                                          @AuthenticationPrincipal Jwt jwt) {
        return service.listApplications(id, jwt.getSubject(), status);
    }
    @GetMapping("/funding-applications/{id}")
    public ApplicationResponse get(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt, Authentication auth) {
        return service.getApplication(id, jwt.getSubject(), isAdmin(auth));
    }
    @PatchMapping("/funding-applications/{id}/status")
    public ApplicationResponse update(@PathVariable Long id, @Valid @RequestBody StatusUpdate request,
                                      @AuthenticationPrincipal Jwt jwt, Authentication auth) {
        return service.updateStatus(id, jwt.getSubject(), isAdmin(auth), request);
    }
    private boolean isAdmin(Authentication auth) {
        return auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
    }
}

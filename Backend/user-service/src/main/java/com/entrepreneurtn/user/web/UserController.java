package com.entrepreneurtn.user.web;

import com.entrepreneurtn.user.service.UserService;
import com.entrepreneurtn.user.web.Dtos.UserResponse;
import com.entrepreneurtn.user.web.Dtos.ProfileRequest;
import com.entrepreneurtn.user.web.Dtos.ProfileResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/users")
@Tag(name = "users", description = "Profils des utilisateurs")
public class UserController {

    private final UserService service;

    public UserController(UserService service) {
        this.service = service;
    }

    @Operation(summary = "Profil de l'utilisateur connecté (lu dans son JWT)")
    @GetMapping("/me")
    public UserResponse me(Authentication authentication) {
        return service.me(authentication);
    }

    @Operation(summary = "Profil applicatif de l'appelant, vide s'il n'a pas encore été renseigné")
    @GetMapping("/me/profile")
    public ProfileResponse profile(@AuthenticationPrincipal Jwt jwt) {
        return service.profile(jwt.getSubject());
    }

    @Operation(summary = "Créer ou remplacer son profil applicatif")
    @PutMapping("/me/profile")
    public ProfileResponse updateProfile(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ProfileRequest request) {
        return service.updateProfile(jwt.getSubject(), request);
    }

    @Operation(summary = "Liste des comptes (ADMIN), 50 au plus par page")
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<UserResponse> list(@RequestParam(defaultValue = "0") int first,
                                   @RequestParam(defaultValue = "20") int max) {
        return service.listUsers(first, max);
    }

    @Operation(summary = "Consulter un compte par son identifiant (ADMIN)")
    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public UserResponse get(@PathVariable String id) {
        return service.getUser(id);
    }
}

package com.entrepreneurtn.user.web;

import com.entrepreneurtn.user.service.UserService;
import com.entrepreneurtn.user.web.Dtos.LoginRequest;
import com.entrepreneurtn.user.web.Dtos.RefreshRequest;
import com.entrepreneurtn.user.web.Dtos.RegisterRequest;
import com.entrepreneurtn.user.web.Dtos.TokenResponse;
import com.entrepreneurtn.user.web.Dtos.UserResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Routes publiques : on n'a pas encore de token pour s'inscrire ou se connecter. */
@RestController
@RequestMapping("/api/auth")
@Tag(name = "auth", description = "Inscription et connexion (comptes gérés par Keycloak)")
@SecurityRequirements
public class AuthController {

    private final UserService service;

    public AuthController(UserService service) {
        this.service = service;
    }

    @Operation(summary = "Créer un compte (rôle ENTREPRENEUR)")
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return service.register(request);
    }

    @Operation(summary = "Se connecter : renvoie le access_token à coller dans Authorize (Swagger) ou en Bearer (Postman)")
    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return service.login(request);
    }

    @Operation(summary = "Obtenir un nouveau access_token avec le refresh_token")
    @PostMapping("/refresh")
    public TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return service.refresh(request.refreshToken());
    }
}

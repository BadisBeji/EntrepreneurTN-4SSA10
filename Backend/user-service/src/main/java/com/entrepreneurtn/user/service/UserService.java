package com.entrepreneurtn.user.service;

import com.entrepreneurtn.user.domain.UserProfile;
import com.entrepreneurtn.user.domain.UserProfileRepository;
import com.entrepreneurtn.user.keycloak.KeycloakClient;
import com.entrepreneurtn.user.keycloak.KeycloakClient.KcUser;
import com.entrepreneurtn.user.keycloak.KeycloakClient.NewUser;
import com.entrepreneurtn.user.keycloak.KeycloakErrors.InvalidCredentialsException;
import com.entrepreneurtn.user.keycloak.KeycloakErrors.RejectedException;
import com.entrepreneurtn.user.keycloak.KeycloakErrors.UnavailableException;
import com.entrepreneurtn.user.keycloak.KeycloakErrors.UserAlreadyExistsException;
import com.entrepreneurtn.user.messaging.DomainEvent;
import com.entrepreneurtn.user.messaging.EventPublisher;
import com.entrepreneurtn.user.web.Dtos.LoginRequest;
import com.entrepreneurtn.user.web.Dtos.RegisterRequest;
import com.entrepreneurtn.user.web.Dtos.TokenResponse;
import com.entrepreneurtn.user.web.Dtos.UserResponse;
import com.entrepreneurtn.user.web.Dtos.ProfileRequest;
import com.entrepreneurtn.user.web.Dtos.ProfileResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Comptes et connexion dans Keycloak, profils applicatifs dans PostgreSQL.
 * Il ne stocke ni ne journalise jamais un mot de passe.
 */
@Service
public class UserService {

    /** Tout compte cree par l'inscription recoit uniquement ce role. ADMIN ne s'obtient jamais par l'API. */
    static final String DEFAULT_ROLE = "ENTREPRENEUR";
    /** Roles techniques de Keycloak, sans interet pour l'application. */
    private static final Set<String> TECHNICAL_ROLES = Set.of("offline_access", "uma_authorization");
    private static final int MAX_PAGE = 50;

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final KeycloakClient keycloak;
    private final EventPublisher publisher;
    private final UserProfileRepository profiles;

    public UserService(KeycloakClient keycloak, EventPublisher publisher, UserProfileRepository profiles) {
        this.keycloak = keycloak;
        this.publisher = publisher;
        this.profiles = profiles;
    }

    // ---------------------------------------------------------------- inscription, connexion

    /**
     * Cree le compte dans Keycloak puis lui donne le role ENTREPRENEUR. Si l'attribution du role echoue, le compte
     * est supprime : on ne laisse pas un compte sans role. L'evenement UserRegistered part ensuite (best effort).
     */
    public UserResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        String fullName = request.fullName().trim().replaceAll("\\s+", " ");
        int space = fullName.indexOf(' ');
        String id = translate(() -> keycloak.createUser(
                new NewUser(email, fullName.substring(0, space), fullName.substring(space + 1), request.password())));
        try {
            translate(() -> {
                keycloak.assignRealmRole(id, DEFAULT_ROLE);
                return null;
            });
        } catch (RuntimeException e) {
            rollback(id);
            throw e;
        }
        publisher.publishSafely(DomainEvent.of(EventPublisher.USER_REGISTERED, "user-service", Map.of(
                "userId", id, "email", email, "registeredAt", Instant.now().toString())));
        return new UserResponse(id, email, fullName, List.of(DEFAULT_ROLE), true, Instant.now());
    }

    public TokenResponse login(LoginRequest request) {
        return toDto(translate(() -> keycloak.passwordLogin(request.email().trim(), request.password())));
    }

    public TokenResponse refresh(String refreshToken) {
        return toDto(translate(() -> keycloak.refresh(refreshToken)));
    }

    // ---------------------------------------------------------------- profils

    @Transactional(readOnly = true)
    public ProfileResponse profile(String userId) {
        return profiles.findById(userId).map(UserService::toProfile)
                .orElseGet(() -> new ProfileResponse(userId, null, null, null, null, null));
    }

    /** Creation concurrente sans conflit de cle ; insertion et mise a jour dans une seule transaction. */
    @Transactional
    public ProfileResponse updateProfile(String userId, ProfileRequest request) {
        Instant now = Instant.now();
        profiles.insertIfAbsent(userId, LocalDateTime.ofInstant(now, ZoneOffset.UTC));
        profiles.updateProfile(userId, request.phone(), request.company(), request.region(), request.bio(), now);
        return toProfile(profiles.findById(userId).orElseThrow());
    }

    private static ProfileResponse toProfile(UserProfile profile) {
        return new ProfileResponse(profile.getUserId(), profile.getPhone(), profile.getCompany(), profile.getRegion(),
                profile.getBio(), profile.getUpdatedAt());
    }

    /** Profil de l'utilisateur connecte, lu dans son JWT (aucun appel a Keycloak). */
    public UserResponse me(Authentication authentication) {
        Jwt jwt = (Jwt) authentication.getPrincipal();
        List<String> roles = authentication.getAuthorities().stream()
                .map(a -> a.getAuthority().replaceFirst("^ROLE_", ""))
                .filter(r -> !TECHNICAL_ROLES.contains(r) && !r.startsWith("default-roles-"))
                .sorted().toList();
        String fullName = jwt.getClaimAsString("name");
        if (fullName == null || fullName.isBlank()) {
            fullName = jwt.getClaimAsString("preferred_username");
        }
        return new UserResponse(jwt.getSubject(), jwt.getClaimAsString("email"), fullName, roles, true, null);
    }

    /** ADMIN : un compte par son identifiant (UUID). 404 s'il n'existe pas. */
    public UserResponse getUser(String id) {
        KcUser user = translate(() -> keycloak.findUser(id))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Utilisateur introuvable"));
        return toResponse(user, translate(() -> keycloak.realmRoles(user.id())));
    }

    /** ADMIN : liste paginee des comptes (50 au plus par page). */
    public List<UserResponse> listUsers(int first, int max) {
        int safeFirst = Math.max(first, 0);
        int safeMax = Math.min(Math.max(max, 1), MAX_PAGE);
        return translate(() -> keycloak.listUsers(safeFirst, safeMax)).stream()
                .map(u -> toResponse(u, translate(() -> keycloak.realmRoles(u.id()))))
                .toList();
    }

    // ---------------------------------------------------------------- outils

    private static UserResponse toResponse(KcUser u, List<String> kcRoles) {
        String fullName = ((u.firstName() == null ? "" : u.firstName()) + " " + (u.lastName() == null ? "" : u.lastName())).trim();
        List<String> roles = kcRoles.stream()
                .filter(r -> !TECHNICAL_ROLES.contains(r) && !r.startsWith("default-roles-"))
                .sorted().toList();
        return new UserResponse(u.id(), u.email(), fullName.isEmpty() ? u.username() : fullName, roles,
                u.enabled() == null || u.enabled(),
                u.createdTimestamp() == null ? null : Instant.ofEpochMilli(u.createdTimestamp()));
    }

    private static TokenResponse toDto(KeycloakClient.TokenResponse t) {
        return new TokenResponse(t.accessToken(), t.refreshToken(), t.expiresIn(), t.refreshExpiresIn(), t.tokenType());
    }

    private void rollback(String userId) {
        try {
            keycloak.deleteUser(userId);
            log.warn("Inscription annulée : compte {} supprimé (rôle non attribué)", userId);
        } catch (RuntimeException e) {
            log.error("Compte {} resté sans rôle : suppression impossible ({})", userId, e.getMessage());
        }
    }

    /** Traduit les erreurs de Keycloak en codes HTTP : 409, 400, 401, 503. */
    private static <T> T translate(Supplier<T> call) {
        try {
            return call.get();
        } catch (UserAlreadyExistsException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, e.getMessage());
        } catch (RejectedException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        } catch (InvalidCredentialsException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, e.getMessage());
        } catch (UnavailableException e) {
            log.error("Keycloak : {}", e.getMessage());
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Service d'authentification indisponible");
        }
    }
}

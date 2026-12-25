package com.entrepreneurtn.user.keycloak;

import com.entrepreneurtn.user.config.KeycloakProperties;
import com.entrepreneurtn.user.keycloak.KeycloakErrors.InvalidCredentialsException;
import com.entrepreneurtn.user.keycloak.KeycloakErrors.RejectedException;
import com.entrepreneurtn.user.keycloak.KeycloakErrors.UnavailableException;
import com.entrepreneurtn.user.keycloak.KeycloakErrors.UserAlreadyExistsException;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.URI;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Seul point de contact avec Keycloak (HTTP, via RestClient). Deux usages :
 * 1. le client public du realm (entrepreneurtn-client) pour login et refresh, comme le fait Postman ;
 * 2. l'API d'administration, avec le compte admin du realm master, pour creer et lire les comptes.
 * Aucun mot de passe n'est conserve ni journalise.
 */
@Component
public class KeycloakClient {

    private static final Logger log = LoggerFactory.getLogger(KeycloakClient.class);
    private static final String TOKEN_URI = "/realms/{realm}/protocol/openid-connect/token";

    private final RestClient http;
    private final KeycloakProperties props;
    private volatile CachedToken adminToken;

    public KeycloakClient(RestClient.Builder builder, KeycloakProperties props) {
        this.http = builder.baseUrl(props.baseUrl()).build();
        this.props = props;
    }

    // ------------------------------------------------------------------ types

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record TokenResponse(@JsonProperty("access_token") String accessToken,
                                @JsonProperty("refresh_token") String refreshToken,
                                @JsonProperty("expires_in") long expiresIn,
                                @JsonProperty("refresh_expires_in") long refreshExpiresIn,
                                @JsonProperty("token_type") String tokenType) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record KcUser(String id, String username, String email, String firstName, String lastName,
                         Boolean enabled, Long createdTimestamp) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record RoleRep(String id, String name) {
    }

    public record NewUser(String email, String firstName, String lastName, String password) {
    }

    private record CachedToken(String value, Instant expiresAt) {
    }

    // ------------------------------------------------------------------ login et refresh (client public)

    /** Mot de passe -> tokens. 401 cote Keycloak (ou 400 invalid_grant) devient InvalidCredentialsException. */
    public TokenResponse passwordLogin(String username, String password) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "password");
        form.add("client_id", props.clientId());
        form.add("username", username);
        form.add("password", password);
        return userToken(form);
    }

    public TokenResponse refresh(String refreshToken) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "refresh_token");
        form.add("client_id", props.clientId());
        form.add("refresh_token", refreshToken);
        return userToken(form);
    }

    private TokenResponse userToken(MultiValueMap<String, String> form) {
        try {
            return requestToken(props.realm(), form);
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode().value() == 400 || e.getStatusCode().value() == 401) {
                throw new InvalidCredentialsException();
            }
            throw new UnavailableException("Keycloak a refusé la demande de token (" + e.getStatusCode() + ")", e);
        } catch (RestClientException e) {
            throw new UnavailableException("Keycloak injoignable", e);
        }
    }

    private TokenResponse requestToken(String realm, MultiValueMap<String, String> form) {
        TokenResponse response = http.post().uri(TOKEN_URI, realm)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(TokenResponse.class);
        if (response == null || response.accessToken() == null) {
            throw new RestClientException("Réponse de token vide");
        }
        return response;
    }

    // ------------------------------------------------------------------ administration des comptes

    /** Cree le compte (actif, mot de passe definitif) et renvoie son identifiant (UUID). */
    public String createUser(NewUser user) {
        Map<String, Object> body = Map.of(
                "username", user.email(),
                "email", user.email(),
                "firstName", user.firstName(),
                "lastName", user.lastName(),
                "enabled", true,
                "emailVerified", true,
                "credentials", List.of(Map.of("type", "password", "value", user.password(), "temporary", false)));
        try {
            ResponseEntity<Void> response = http.post().uri("/admin/realms/{realm}/users", props.realm())
                    .header(HttpHeaders.AUTHORIZATION, bearer())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();
            URI location = response.getHeaders().getLocation();
            if (location == null) {
                throw new UnavailableException("Keycloak n'a pas renvoyé l'identifiant du compte créé", null);
            }
            String path = location.getPath();
            return path.substring(path.lastIndexOf('/') + 1);
        } catch (HttpClientErrorException.Conflict e) {
            throw new UserAlreadyExistsException();
        } catch (HttpClientErrorException e) {
            throw adminError(e);
        } catch (RestClientException e) {
            throw new UnavailableException("Keycloak injoignable", e);
        }
    }

    /** Donne un role de realm (ex. ENTREPRENEUR) a un compte. */
    public void assignRealmRole(String userId, String roleName) {
        try {
            RoleRep role = http.get().uri("/admin/realms/{realm}/roles/{role}", props.realm(), roleName)
                    .header(HttpHeaders.AUTHORIZATION, bearer())
                    .retrieve()
                    .body(RoleRep.class);
            if (role == null || role.id() == null) {
                throw new UnavailableException("Rôle " + roleName + " introuvable dans le realm", null);
            }
            http.post().uri("/admin/realms/{realm}/users/{id}/role-mappings/realm", props.realm(), userId)
                    .header(HttpHeaders.AUTHORIZATION, bearer())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(List.of(Map.of("id", role.id(), "name", role.name())))
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException e) {
            throw adminError(e);
        } catch (RestClientException e) {
            throw new UnavailableException("Keycloak injoignable", e);
        }
    }

    /** Vide si l'identifiant est inconnu (ou mal forme). */
    public Optional<KcUser> findUser(String id) {
        try {
            return Optional.ofNullable(http.get().uri("/admin/realms/{realm}/users/{id}", props.realm(), id)
                    .header(HttpHeaders.AUTHORIZATION, bearer())
                    .retrieve()
                    .body(KcUser.class));
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode().value() == 404 || e.getStatusCode().value() == 400) {
                return Optional.empty();
            }
            throw adminError(e);
        } catch (RestClientException e) {
            throw new UnavailableException("Keycloak injoignable", e);
        }
    }

    public List<KcUser> listUsers(int first, int max) {
        try {
            KcUser[] users = http.get()
                    .uri("/admin/realms/{realm}/users?first={first}&max={max}", props.realm(), first, max)
                    .header(HttpHeaders.AUTHORIZATION, bearer())
                    .retrieve()
                    .body(KcUser[].class);
            return users == null ? List.of() : Arrays.asList(users);
        } catch (HttpClientErrorException e) {
            throw adminError(e);
        } catch (RestClientException e) {
            throw new UnavailableException("Keycloak injoignable", e);
        }
    }

    /** Noms des roles de realm attribues a un compte (les roles techniques de Keycloak sont filtres par le service). */
    public List<String> realmRoles(String userId) {
        try {
            RoleRep[] roles = http.get().uri("/admin/realms/{realm}/users/{id}/role-mappings/realm", props.realm(), userId)
                    .header(HttpHeaders.AUTHORIZATION, bearer())
                    .retrieve()
                    .body(RoleRep[].class);
            return roles == null ? List.of() : Arrays.stream(roles).map(RoleRep::name).toList();
        } catch (HttpClientErrorException e) {
            throw adminError(e);
        } catch (RestClientException e) {
            throw new UnavailableException("Keycloak injoignable", e);
        }
    }

    /** Utilise pour annuler une inscription dont l'attribution du role a echoue (pas de compte orphelin). */
    public void deleteUser(String userId) {
        try {
            http.delete().uri("/admin/realms/{realm}/users/{id}", props.realm(), userId)
                    .header(HttpHeaders.AUTHORIZATION, bearer())
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientException e) {
            throw new UnavailableException("Suppression du compte " + userId + " impossible", e);
        }
    }

    // ------------------------------------------------------------------ jeton d'administration

    private String bearer() {
        return "Bearer " + adminAccessToken();
    }

    /** Token admin du realm master (admin-cli), garde en memoire jusqu'a 20 s avant son expiration. */
    private String adminAccessToken() {
        CachedToken cached = adminToken;
        if (cached != null && cached.expiresAt().isAfter(Instant.now().plusSeconds(20))) {
            return cached.value();
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "password");
        form.add("client_id", props.adminClientId());
        form.add("username", props.adminUsername());
        form.add("password", props.adminPassword());
        try {
            TokenResponse token = requestToken(props.adminRealm(), form);
            adminToken = new CachedToken(token.accessToken(), Instant.now().plusSeconds(token.expiresIn()));
            return token.accessToken();
        } catch (RestClientException e) {
            throw new UnavailableException("Connexion administrateur à Keycloak impossible "
                    + "(vérifier KEYCLOAK_ADMIN_USER et KEYCLOAK_ADMIN_PASSWORD)", e);
        }
    }

    /** 400 -> donnees refusees ; 401 / 403 -> jeton admin refuse (on l'oublie) ; reste -> indisponible. */
    private RuntimeException adminError(HttpClientErrorException e) {
        int status = e.getStatusCode().value();
        if (status == 400) {
            return new RejectedException(extractMessage(e));
        }
        if (status == 401 || status == 403) {
            adminToken = null;
            log.warn("Keycloak a refusé le jeton d'administration ({})", status);
        }
        return new UnavailableException("Keycloak a refusé la requête d'administration (" + e.getStatusCode() + ")", e);
    }

    private static String extractMessage(HttpClientErrorException e) {
        String body = e.getResponseBodyAsString();
        if (body.contains("\"errorMessage\"")) {
            int start = body.indexOf("\"errorMessage\"");
            int open = body.indexOf('"', body.indexOf(':', start) + 1);
            int close = body.indexOf('"', open + 1);
            if (open > 0 && close > open) {
                return body.substring(open + 1, close);
            }
        }
        return "Données refusées par Keycloak";
    }
}

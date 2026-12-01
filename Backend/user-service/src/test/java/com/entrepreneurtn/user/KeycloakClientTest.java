package com.entrepreneurtn.user;

import com.entrepreneurtn.user.config.KeycloakProperties;
import com.entrepreneurtn.user.keycloak.KeycloakClient;
import com.entrepreneurtn.user.keycloak.KeycloakClient.NewUser;
import com.entrepreneurtn.user.keycloak.KeycloakErrors.InvalidCredentialsException;
import com.entrepreneurtn.user.keycloak.KeycloakErrors.RejectedException;
import com.entrepreneurtn.user.keycloak.KeycloakErrors.UnavailableException;
import com.entrepreneurtn.user.keycloak.KeycloakErrors.UserAlreadyExistsException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/** La vraie conversation HTTP avec Keycloak (URL, formulaire, en-tetes, JSON), contre un serveur simule. */
class KeycloakClientTest {

    private static final String BASE = "http://keycloak.test";
    private static final String ADMIN_TOKEN = """
            {"access_token":"admin-tok","expires_in":60,"token_type":"Bearer"}""";

    private MockRestServiceServer server;
    private KeycloakClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new KeycloakClient(builder, new KeycloakProperties(BASE, "entrepreneurtn", "entrepreneurtn-client",
                "master", "admin-cli", "admin", "admin"));
    }

    private void expectAdminToken() {
        server.expect(requestTo(BASE + "/realms/master/protocol/openid-connect/token"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_FORM_URLENCODED))
                .andExpect(content().string(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("grant_type=password"),
                        org.hamcrest.Matchers.containsString("client_id=admin-cli"))))
                .andRespond(withSuccess(ADMIN_TOKEN, MediaType.APPLICATION_JSON));
    }

    @Test
    void passwordLoginSendsTheFormToTheAppRealmAndMapsTheTokens() {
        server.expect(requestTo(BASE + "/realms/entrepreneurtn/protocol/openid-connect/token"))
                .andExpect(content().string(org.hamcrest.Matchers.allOf(
                        org.hamcrest.Matchers.containsString("grant_type=password"),
                        org.hamcrest.Matchers.containsString("client_id=entrepreneurtn-client"),
                        org.hamcrest.Matchers.containsString("username=a%40b.tn"))))
                .andRespond(withSuccess("""
                        {"access_token":"A","refresh_token":"R","expires_in":3600,"refresh_expires_in":1800,
                         "token_type":"Bearer","scope":"profile email"}""", MediaType.APPLICATION_JSON));

        KeycloakClient.TokenResponse token = client.passwordLogin("a@b.tn", "pw");

        assertThat(token.accessToken()).isEqualTo("A");
        assertThat(token.refreshToken()).isEqualTo("R");
        assertThat(token.expiresIn()).isEqualTo(3600);
        server.verify();
    }

    @Test
    void badCredentialsFrom401Or400BecomeInvalidCredentials() {
        server.expect(once(), requestTo(BASE + "/realms/entrepreneurtn/protocol/openid-connect/token"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":\"invalid_grant\"}"));
        assertThatThrownBy(() -> client.passwordLogin("a@b.tn", "mauvais")).isInstanceOf(InvalidCredentialsException.class);
        server.reset();

        server.expect(once(), requestTo(BASE + "/realms/entrepreneurtn/protocol/openid-connect/token"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":\"invalid_grant\",\"error_description\":\"Token is not active\"}"));
        assertThatThrownBy(() -> client.refresh("expire")).isInstanceOf(InvalidCredentialsException.class);
    }

    @Test
    void aKeycloakServerErrorIsUnavailableNotInvalidCredentials() {
        server.expect(requestTo(BASE + "/realms/entrepreneurtn/protocol/openid-connect/token"))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));
        assertThatThrownBy(() -> client.passwordLogin("a@b.tn", "pw")).isInstanceOf(UnavailableException.class);
    }

    @Test
    void createUserUsesTheAdminTokenAndReadsTheIdFromLocation() {
        expectAdminToken();
        server.expect(requestTo(BASE + "/admin/realms/entrepreneurtn/users"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer admin-tok"))
                .andExpect(jsonPath("$.username").value("sarra@exemple.tn"))
                .andExpect(jsonPath("$.email").value("sarra@exemple.tn"))
                .andExpect(jsonPath("$.firstName").value("Sarra"))
                .andExpect(jsonPath("$.lastName").value("Ben Ali"))
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.credentials[0].type").value("password"))
                .andExpect(jsonPath("$.credentials[0].value").value("Secret#2026"))
                .andExpect(jsonPath("$.credentials[0].temporary").value(false))
                .andRespond(withStatus(HttpStatus.CREATED)
                        .location(URI.create(BASE + "/admin/realms/entrepreneurtn/users/5d2c-uuid")));

        String id = client.createUser(new NewUser("sarra@exemple.tn", "Sarra", "Ben Ali", "Secret#2026"));

        assertThat(id).isEqualTo("5d2c-uuid");
        server.verify();
    }

    @Test
    void theAdminTokenIsReusedWhileItIsValid() {
        expectAdminToken();                                   // une seule fois
        for (int i = 0; i < 2; i++) {
            server.expect(requestTo(BASE + "/admin/realms/entrepreneurtn/users/u-1"))
                    .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer admin-tok"))
                    .andRespond(withSuccess("{\"id\":\"u-1\",\"username\":\"x\"}", MediaType.APPLICATION_JSON));
        }
        assertThat(client.findUser("u-1")).isPresent();
        assertThat(client.findUser("u-1")).isPresent();
        server.verify();
    }

    @Test
    void existingAccountIs409AndRejectedDataIs400() {
        expectAdminToken();
        server.expect(requestTo(BASE + "/admin/realms/entrepreneurtn/users"))
                .andRespond(withStatus(HttpStatus.CONFLICT).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"errorMessage\":\"User exists with same username\"}"));
        assertThatThrownBy(() -> client.createUser(new NewUser("a@b.tn", "A", "B", "Secret#2026")))
                .isInstanceOf(UserAlreadyExistsException.class);
        server.reset();                                       // le token admin est deja en cache : pas de nouvel appel

        server.expect(requestTo(BASE + "/admin/realms/entrepreneurtn/users"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"errorMessage\":\"Invalid password: minimum length 12.\"}"));
        assertThatThrownBy(() -> client.createUser(new NewUser("c@d.tn", "C", "D", "court")))
                .isInstanceOf(RejectedException.class)
                .hasMessage("Invalid password: minimum length 12.");
    }

    @Test
    void wrongAdminCredentialsAreUnavailableWithAHelpfulMessage() {
        server.expect(requestTo(BASE + "/realms/master/protocol/openid-connect/token"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));
        assertThatThrownBy(() -> client.findUser("u-1"))
                .isInstanceOf(UnavailableException.class)
                .hasMessageContaining("KEYCLOAK_ADMIN_PASSWORD");
    }

    @Test
    void assignRealmRoleLooksTheRoleUpThenMapsIt() {
        expectAdminToken();
        server.expect(requestTo(BASE + "/admin/realms/entrepreneurtn/roles/ENTREPRENEUR"))
                .andRespond(withSuccess("{\"id\":\"role-id\",\"name\":\"ENTREPRENEUR\",\"composite\":false}", MediaType.APPLICATION_JSON));
        server.expect(requestTo(BASE + "/admin/realms/entrepreneurtn/users/u-1/role-mappings/realm"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$[0].id").value("role-id"))
                .andExpect(jsonPath("$[0].name").value("ENTREPRENEUR"))
                .andRespond(withStatus(HttpStatus.NO_CONTENT));

        client.assignRealmRole("u-1", "ENTREPRENEUR");

        server.verify();
    }

    @Test
    void unknownOrMalformedUserIdIsEmptyNotAnError() {
        expectAdminToken();
        server.expect(requestTo(BASE + "/admin/realms/entrepreneurtn/users/nope"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));
        assertThat(client.findUser("nope")).isEmpty();
    }
}

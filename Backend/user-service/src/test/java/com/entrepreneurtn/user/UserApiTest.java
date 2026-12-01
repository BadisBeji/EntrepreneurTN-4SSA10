package com.entrepreneurtn.user;

import com.entrepreneurtn.user.keycloak.KeycloakClient;
import com.entrepreneurtn.user.keycloak.KeycloakClient.KcUser;
import com.entrepreneurtn.user.keycloak.KeycloakClient.TokenResponse;
import com.entrepreneurtn.user.keycloak.KeycloakErrors.InvalidCredentialsException;
import com.entrepreneurtn.user.keycloak.KeycloakErrors.RejectedException;
import com.entrepreneurtn.user.keycloak.KeycloakErrors.UnavailableException;
import com.entrepreneurtn.user.keycloak.KeycloakErrors.UserAlreadyExistsException;
import com.entrepreneurtn.user.messaging.DomainEvent;
import com.entrepreneurtn.user.messaging.EventPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class UserApiTest {

    @Autowired MockMvc mvc;
    @MockitoBean KeycloakClient keycloak;
    @MockitoBean EventPublisher publisher;

    static RequestPostProcessor entrepreneur() {
        return jwt().jwt(j -> j.subject("uid-1").claim("preferred_username", "badis")
                        .claim("email", "badis@exemple.tn").claim("name", "Badis Beji"))
                .authorities(new SimpleGrantedAuthority("ROLE_ENTREPRENEUR"),
                        new SimpleGrantedAuthority("ROLE_offline_access"),
                        new SimpleGrantedAuthority("ROLE_default-roles-entrepreneurtn"));
    }

    static RequestPostProcessor admin() {
        return jwt().jwt(j -> j.subject("admin-1")).authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    @BeforeEach
    void reset() {
        Mockito.reset(keycloak, publisher);
    }

    private static final String REGISTER = """
            {"email":"Nouveau@Exemple.tn","password":"Secret#2026","fullName":"Sarra  Ben Ali"}""";

    // ------------------------------------------------------------ inscription

    @Test
    void registerCreatesTheAccountWithTheEntrepreneurRoleOnly() throws Exception {
        when(keycloak.createUser(any())).thenReturn("new-uuid");

        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(REGISTER))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("new-uuid"))
                .andExpect(jsonPath("$.email").value("nouveau@exemple.tn"))
                .andExpect(jsonPath("$.fullName").value("Sarra Ben Ali"))
                .andExpect(jsonPath("$.roles[0]").value("ENTREPRENEUR"))
                .andExpect(jsonPath("$.roles.length()").value(1))
                .andExpect(jsonPath("$.password").doesNotExist());

        ArgumentCaptor<KeycloakClient.NewUser> user = ArgumentCaptor.forClass(KeycloakClient.NewUser.class);
        verify(keycloak).createUser(user.capture());
        assertThat(user.getValue().email()).isEqualTo("nouveau@exemple.tn");
        assertThat(user.getValue().firstName()).isEqualTo("Sarra");
        assertThat(user.getValue().lastName()).isEqualTo("Ben Ali");
        verify(keycloak).assignRealmRole("new-uuid", "ENTREPRENEUR");

        ArgumentCaptor<DomainEvent> event = ArgumentCaptor.forClass(DomainEvent.class);
        verify(publisher).publishSafely(event.capture());
        assertThat(event.getValue().type()).isEqualTo("UserRegistered");
        assertThat(event.getValue().data()).containsEntry("userId", "new-uuid").containsEntry("email", "nouveau@exemple.tn");
        assertThat(event.getValue().data().toString()).doesNotContain("Secret");
    }

    @Test
    void registerIsPublicAndIgnoresAnyRoleSentByTheClient() throws Exception {
        when(keycloak.createUser(any())).thenReturn("uid");
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"a@b.tn\",\"password\":\"Secret#2026\",\"fullName\":\"Aa Bb\",\"role\":\"ADMIN\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.roles[0]").value("ENTREPRENEUR"));
        verify(keycloak, never()).assignRealmRole(anyString(), eq("ADMIN"));
    }

    @Test
    void duplicateEmailIs409AndNothingIsPublished() throws Exception {
        when(keycloak.createUser(any())).thenThrow(new UserAlreadyExistsException());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(REGISTER))
                .andExpect(status().isConflict())
                .andExpect(header().string("Content-Type", org.hamcrest.Matchers.containsString("problem+json")));
        verify(publisher, never()).publishSafely(any());
    }

    @Test
    void invalidRegistrationsAre400() throws Exception {
        for (String body : new String[]{
                "{\"email\":\"pas-un-email\",\"password\":\"Secret#2026\",\"fullName\":\"Aa Bb\"}",
                "{\"email\":\"a@b.tn\",\"password\":\"court\",\"fullName\":\"Aa Bb\"}",
                "{\"email\":\"a@b.tn\",\"password\":\"Secret#2026\",\"fullName\":\"Mononyme\"}",
                "{\"email\":\"a@b.tn\",\"password\":\"Secret#2026\"}"}) {
            mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verify(keycloak, never()).createUser(any());
    }

    @Test
    void keycloakRejectingThePasswordIs400() throws Exception {
        when(keycloak.createUser(any())).thenThrow(new RejectedException("Invalid password: minimum length 12"));
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(REGISTER))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Invalid password: minimum length 12"));
    }

    @Test
    void keycloakDownIs503WithoutLeakingDetails() throws Exception {
        when(keycloak.createUser(any())).thenThrow(new UnavailableException("connect refused localhost:8180", null));
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(REGISTER))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value("Service d'authentification indisponible"));
    }

    @Test
    void ifTheRoleCannotBeAssignedTheAccountIsRolledBack() throws Exception {
        when(keycloak.createUser(any())).thenReturn("orphan-uuid");
        Mockito.doThrow(new UnavailableException("rôle introuvable", null)).when(keycloak).assignRealmRole(anyString(), anyString());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(REGISTER))
                .andExpect(status().isServiceUnavailable());
        verify(keycloak).deleteUser("orphan-uuid");
        verify(publisher, never()).publishSafely(any());
    }

    // ------------------------------------------------------------ login et refresh

    @Test
    void loginReturnsTheTokensAndIsPublic() throws Exception {
        when(keycloak.passwordLogin("badis@exemple.tn", "Secret#2026"))
                .thenReturn(new TokenResponse("acc-123", "ref-456", 3600, 1800, "Bearer"));
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\" badis@exemple.tn \",\"password\":\"Secret#2026\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("acc-123"))
                .andExpect(jsonPath("$.refreshToken").value("ref-456"))
                .andExpect(jsonPath("$.expiresIn").value(3600))
                .andExpect(jsonPath("$.tokenType").value("Bearer"));
    }

    @Test
    void wrongPasswordIs401() throws Exception {
        when(keycloak.passwordLogin(anyString(), anyString())).thenThrow(new InvalidCredentialsException());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"badis@exemple.tn\",\"password\":\"mauvais\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Identifiants invalides"));
    }

    @Test
    void loginWithMissingFieldsIs400() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{\"email\":\"x@y.tn\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void refreshExchangesTheRefreshTokenAndInvalidOneIs401() throws Exception {
        when(keycloak.refresh("good")).thenReturn(new TokenResponse("new-acc", "new-ref", 3600, 1800, "Bearer"));
        when(keycloak.refresh("bad")).thenThrow(new InvalidCredentialsException());
        mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON).content("{\"refreshToken\":\"good\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.accessToken").value("new-acc"));
        mvc.perform(post("/api/auth/refresh").contentType(MediaType.APPLICATION_JSON).content("{\"refreshToken\":\"bad\"}"))
                .andExpect(status().isUnauthorized());
    }

    // ------------------------------------------------------------ profils

    @Test
    void meReturnsTheProfileFromTheJwtWithoutCallingKeycloak() throws Exception {
        mvc.perform(get("/api/users/me").with(entrepreneur()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("uid-1"))
                .andExpect(jsonPath("$.email").value("badis@exemple.tn"))
                .andExpect(jsonPath("$.fullName").value("Badis Beji"))
                .andExpect(jsonPath("$.roles.length()").value(1))
                .andExpect(jsonPath("$.roles[0]").value("ENTREPRENEUR"));
        Mockito.verifyNoInteractions(keycloak);
    }

    @Test
    void protectedRoutesWithoutTokenAre401() throws Exception {
        mvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users/abc")).andExpect(status().isUnauthorized());
    }

    @Test
    void adminRoutesAreForbiddenToANormalUser() throws Exception {
        mvc.perform(get("/api/users").with(entrepreneur())).andExpect(status().isForbidden());
        mvc.perform(get("/api/users/abc").with(entrepreneur())).andExpect(status().isForbidden());
        Mockito.verifyNoInteractions(keycloak);
    }

    @Test
    void adminCanGetAUserWithItsRolesAndUnknownIdIs404() throws Exception {
        when(keycloak.findUser("u-1")).thenReturn(Optional.of(
                new KcUser("u-1", "sarra@exemple.tn", "sarra@exemple.tn", "Sarra", "Ben Ali", true, 1796100000000L)));
        when(keycloak.realmRoles("u-1")).thenReturn(List.of("ENTREPRENEUR", "default-roles-entrepreneurtn", "offline_access"));
        when(keycloak.findUser("inconnu")).thenReturn(Optional.empty());

        mvc.perform(get("/api/users/u-1").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Sarra Ben Ali"))
                .andExpect(jsonPath("$.roles.length()").value(1))
                .andExpect(jsonPath("$.roles[0]").value("ENTREPRENEUR"))
                .andExpect(jsonPath("$.createdAt").exists());
        mvc.perform(get("/api/users/inconnu").with(admin())).andExpect(status().isNotFound());
    }

    @Test
    void adminListIsPaginatedAndCappedAt50() throws Exception {
        when(keycloak.listUsers(anyInt(), anyInt())).thenReturn(List.of(
                new KcUser("u-1", "a@b.tn", "a@b.tn", "Aa", "Bb", true, null),
                new KcUser("u-2", "c@d.tn", "c@d.tn", null, null, false, null)));
        when(keycloak.realmRoles(anyString())).thenReturn(List.of("ENTREPRENEUR"));

        mvc.perform(get("/api/users?first=0&max=1000").with(admin()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[1].fullName").value("c@d.tn"))   // sans nom : on affiche le username
                .andExpect(jsonPath("$[1].enabled").value(false));
        verify(keycloak, times(1)).listUsers(0, 50);
    }
}

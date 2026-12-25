package com.entrepreneurtn.user;

import com.entrepreneurtn.user.domain.UserProfileRepository;
import com.entrepreneurtn.user.keycloak.KeycloakClient;
import com.entrepreneurtn.user.messaging.EventPublisher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class UserProfileApiTest {

    private static final String URL = "/api/users/me/profile";
    private static final String ALICE = "7c579b63-ceac-4d07-8b29-f601d4a50898";
    private static final String BOB = "9cd06a2d-c068-4225-8aa7-72d09a06104b";
    private static final String PROFILE = """
            {"phone":"+216 20 123 456","company":"Atelier TN","region":"Tunis","bio":"Mon activité."}
            """;

    @Autowired MockMvc mvc;
    @Autowired UserProfileRepository profiles;
    @MockitoBean KeycloakClient keycloak;
    @MockitoBean EventPublisher publisher;

    @BeforeEach
    void cleanProfiles() {
        profiles.deleteAll();
    }

    private static RequestPostProcessor as(String userId) {
        // Le nom d'authentification differe du sub : seule l'identite Keycloak doit servir de cle.
        return jwt().jwt(j -> j.subject(userId).claim("preferred_username", "nom-public"));
    }

    @Test
    void missingProfileIs200WithNullFieldsAndDoesNotCreateARow() throws Exception {
        mvc.perform(get(URL).with(as(ALICE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(ALICE))
                .andExpect(jsonPath("$.phone").value(nullValue()))
                .andExpect(jsonPath("$.company").value(nullValue()))
                .andExpect(jsonPath("$.region").value(nullValue()))
                .andExpect(jsonPath("$.bio").value(nullValue()))
                .andExpect(jsonPath("$.updatedAt").value(nullValue()));
        assertThat(profiles.count()).isZero();
        verifyNoInteractions(keycloak, publisher);
    }

    @Test
    void putCreatesAPersistedProfileAndGetReadsIt() throws Exception {
        mvc.perform(put(URL).with(as(ALICE)).contentType(MediaType.APPLICATION_JSON).content(PROFILE))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(ALICE))
                .andExpect(jsonPath("$.phone").value("+216 20 123 456"))
                .andExpect(jsonPath("$.updatedAt").isNotEmpty());
        mvc.perform(get(URL).with(as(ALICE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.company").value("Atelier TN"))
                .andExpect(jsonPath("$.region").value("Tunis"))
                .andExpect(jsonPath("$.bio").value("Mon activité."));
        assertThat(profiles.findById(ALICE).orElseThrow().getPhone()).isEqualTo("+216 20 123 456");
        assertThat(profiles.count()).isOne();
        verifyNoInteractions(keycloak, publisher);
    }

    @Test
    void repeatedPutReplacesAllFieldsWithoutCreatingDuplicateRows() throws Exception {
        mvc.perform(put(URL).with(as(ALICE)).contentType(MediaType.APPLICATION_JSON).content(PROFILE))
                .andExpect(status().isOk());
        var firstUpdate = profiles.findById(ALICE).orElseThrow().getUpdatedAt();
        String replacement = """
                {"phone":"123456","company":"Nouvelle société","region":"Sfax","bio":"Nouvelle bio"}
                """;
        for (int i = 0; i < 2; i++) {
            mvc.perform(put(URL).with(as(ALICE)).contentType(MediaType.APPLICATION_JSON).content(replacement))
                    .andExpect(status().isOk());
        }
        mvc.perform(get(URL).with(as(ALICE)))
                .andExpect(jsonPath("$.company").value("Nouvelle société"))
                .andExpect(jsonPath("$.phone").value("123456"))
                .andExpect(jsonPath("$.region").value("Sfax"))
                .andExpect(jsonPath("$.bio").value("Nouvelle bio"));
        assertThat(profiles.count()).isOne();
        assertThat(profiles.findById(ALICE).orElseThrow().getUpdatedAt()).isAfterOrEqualTo(firstUpdate);
    }

    @Test
    void emptyOrNullFieldsClearTheProfileAndOmittedFieldsAreReplacedWithNull() throws Exception {
        mvc.perform(put(URL).with(as(ALICE)).contentType(MediaType.APPLICATION_JSON).content(PROFILE))
                .andExpect(status().isOk());
        mvc.perform(put(URL).with(as(ALICE)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"\",\"company\":null}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phone").value(""))
                .andExpect(jsonPath("$.company").value(nullValue()))
                .andExpect(jsonPath("$.region").value(nullValue()))
                .andExpect(jsonPath("$.bio").value(nullValue()));
        mvc.perform(put(URL).with(as(ALICE)).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phone").value(nullValue()));
        assertThat(profiles.count()).isOne();
    }

    static Stream<String> invalidProfiles() {
        return Stream.of(
                "{\"phone\":\"12345\"}",
                "{\"phone\":\"123456789012345678901\"}",
                "{\"phone\":\"abc123456\"}",
                "{\"phone\":\"123-456\"}",
                "{\"phone\":\"      \"}",
                "{\"company\":\"" + "a".repeat(151) + "\"}",
                "{\"region\":\"" + "a".repeat(101) + "\"}",
                "{\"bio\":\"" + "a".repeat(501) + "\"}");
    }

    @ParameterizedTest
    @MethodSource("invalidProfiles")
    void invalidProfileIs400AndDoesNotChangeTheExistingProfile(String body) throws Exception {
        mvc.perform(put(URL).with(as(ALICE)).contentType(MediaType.APPLICATION_JSON).content(PROFILE))
                .andExpect(status().isOk());
        mvc.perform(put(URL).with(as(ALICE)).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        assertThat(profiles.findById(ALICE).orElseThrow().getCompany()).isEqualTo("Atelier TN");
    }

    @Test
    void maximumFieldLengthsAreAccepted() throws Exception {
        String body = "{\"phone\":\"" + "1".repeat(20) + "\",\"company\":\"" + "a".repeat(150)
                + "\",\"region\":\"" + "a".repeat(100) + "\",\"bio\":\"" + "a".repeat(500) + "\"}";
        mvc.perform(put(URL).with(as(ALICE)).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
    }

    @Test
    void getAndPutWithoutTokenAre401() throws Exception {
        mvc.perform(get(URL)).andExpect(status().isUnauthorized());
        mvc.perform(put(URL).contentType(MediaType.APPLICATION_JSON).content(PROFILE))
                .andExpect(status().isUnauthorized());
        assertThat(profiles.count()).isZero();
    }

    @Test
    void callersCannotReadOrOverwriteAnotherProfileByForgingAnId() throws Exception {
        mvc.perform(put(URL).with(as(ALICE)).contentType(MediaType.APPLICATION_JSON).content(PROFILE))
                .andExpect(status().isOk());
        mvc.perform(get(URL).param("userId", ALICE).with(as(BOB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(BOB))
                .andExpect(jsonPath("$.company").value(nullValue()));
        mvc.perform(put(URL).param("userId", ALICE).with(as(BOB)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"userId\":\"" + ALICE + "\",\"id\":\"" + ALICE + "\",\"company\":\"Profil Bob\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value(BOB));
        mvc.perform(get(URL).with(as(ALICE)))
                .andExpect(jsonPath("$.company").value("Atelier TN"));
        assertThat(profiles.findById(BOB).orElseThrow().getCompany()).isEqualTo("Profil Bob");
        assertThat(profiles.count()).isEqualTo(2);
        mvc.perform(get("/api/users/{id}/profile", ALICE).with(as(BOB))).andExpect(status().isNotFound());
        mvc.perform(put("/api/users/{id}/profile", ALICE).with(as(BOB))
                        .contentType(MediaType.APPLICATION_JSON).content(PROFILE))
                .andExpect(status().isNotFound());
        verifyNoInteractions(keycloak, publisher);
    }
}

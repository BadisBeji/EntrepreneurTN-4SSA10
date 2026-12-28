package com.entrepreneurtn.legal;

import com.entrepreneurtn.legal.client.RoadmapClient;
import com.entrepreneurtn.legal.domain.TrackingRepository;
import com.entrepreneurtn.legal.messaging.DomainEvent;
import com.entrepreneurtn.legal.messaging.EventPublisher;
import com.entrepreneurtn.legal.service.LegalService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.FeignException;
import feign.Request;
import feign.RetryableException;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class LegalApiTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired LegalService service;
    @Autowired TrackingRepository trackings;
    @MockitoBean EventPublisher publisher;
    @MockitoBean RoadmapClient roadmap;

    static Request feignRequest() {
        return Request.create(Request.HttpMethod.GET, "http://roadmap-service/api/projects/1",
                Map.of(), new byte[0], java.nio.charset.StandardCharsets.UTF_8, null);
    }

    static FeignException forbidden() {
        return new FeignException.Forbidden("Forbidden", feignRequest(), new byte[0], Map.of());
    }

    static FeignException notFound() {
        return new FeignException.NotFound("Not Found", feignRequest(), new byte[0], Map.of());
    }

    static FeignException roadmapDown() {
        return new RetryableException(-1, "Connection refused", Request.HttpMethod.GET, 1000L, feignRequest());
    }

    static RequestPostProcessor user(String sub) {
        return jwt().jwt(j -> j.subject(sub).claim("preferred_username", sub))
                .authorities(new SimpleGrantedAuthority("ROLE_ENTREPRENEUR"));
    }

    static RequestPostProcessor admin() {
        return jwt().jwt(j -> j.subject("admin-1"))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    // ---------------------------------------------------------------- outils

    private JsonNode createProcedure(String title, String projectType, String... documents) throws Exception {
        String body = json.writeValueAsString(Map.of(
                "title", title,
                "description", "Description de " + title,
                "authority", "RNE",
                "projectType", projectType,
                "estimatedDays", 5,
                "documents", List.of(
                        Map.of("name", documents.length > 0 ? documents[0] : "Formulaire", "mandatory", true),
                        Map.of("name", "Justificatif", "mandatory", false))));
        String response = mvc.perform(post("/api/procedures").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(response);
    }

    private long procedureId(String title, String projectType) throws Exception {
        return createProcedure(title, projectType).get("id").asLong();
    }

    private long startTracking(long projectId, long procedureId, String owner) throws Exception {
        String body = json.writeValueAsString(Map.of("projectId", projectId, "procedureId", procedureId));
        String response = mvc.perform(post("/api/trackings").with(user(owner))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(response).get("id").asLong();
    }

    private JsonNode patchStatus(long trackingId, String status, String owner) throws Exception {
        String response = mvc.perform(patch("/api/trackings/" + trackingId + "/status").with(user(owner))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"" + status + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(response);
    }

    // ---------------------------------------------------------------- securite

    @Test
    void withoutTokenIs401() throws Exception {
        mvc.perform(get("/api/procedures")).andExpect(status().isUnauthorized());
    }

    @Test
    void swaggerDocsArePublic() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }

    // ---------------------------------------------------------------- catalogue

    @Test
    void catalogueFiltersByProjectType() throws Exception {
        createProcedure("Déclaration fiscale cataloque", "SOCIETE");
        createProcedure("Affiliation CNSS catalogue", "INDIVIDUEL");

        mvc.perform(get("/api/procedures?projectType=SOCIETE").with(user("catalogue-owner")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.projectType != 'SOCIETE')]").isEmpty())
                .andExpect(jsonPath("$[?(@.title == 'Déclaration fiscale cataloque')]").isNotEmpty());

        mvc.perform(get("/api/procedures?projectType=societe").with(user("catalogue-owner")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.projectType != 'SOCIETE')]").isEmpty());

        mvc.perform(get("/api/procedures?projectType=ARCHIVE").with(user("catalogue-owner")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    void adminCreatesProcedureAndReadsItBack() throws Exception {
        JsonNode created = createProcedure("Immatriculation au RNE test", "societe");

        assertThat(created.get("projectType").asText()).isEqualTo("SOCIETE");
        assertThat(created.get("documents")).hasSize(2);

        mvc.perform(get("/api/procedures/" + created.get("id").asLong()).with(user("lecteur")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Immatriculation au RNE test"))
                .andExpect(jsonPath("$.documents[0].name").value("Formulaire"))
                .andExpect(jsonPath("$.documents[0].mandatory").value(true))
                .andExpect(jsonPath("$.documents[1].mandatory").value(false));
    }

    @Test
    void createProcedureReturnsLocationHeader() throws Exception {
        String body = json.writeValueAsString(Map.of("title", "Démarche avec Location", "authority", "DGI",
                "projectType", "STARTUP"));
        mvc.perform(post("/api/procedures").with(admin()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"));
    }

    @Test
    void entrepreneurCannotCreateProcedure() throws Exception {
        String body = json.writeValueAsString(Map.of("title", "Démarche interdite", "authority", "DGI",
                "projectType", "SOCIETE"));
        mvc.perform(post("/api/procedures").with(user("pas-admin")).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
    }

    @Test
    void invalidProcedureIs400ProblemJson() throws Exception {
        String body = json.writeValueAsString(Map.of("authority", "DGI", "projectType", "SOCIETE"));
        mvc.perform(post("/api/procedures").with(admin()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Content-Type",
                        org.hamcrest.Matchers.containsString("problem+json")));
    }

    @Test
    void invalidProjectTypeIs400() throws Exception {
        String body = json.writeValueAsString(Map.of("title", "Type inconnu", "authority", "DGI",
                "projectType", "ASSOCIATION"));
        mvc.perform(post("/api/procedures").with(admin()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void duplicateProcedureIs409() throws Exception {
        createProcedure("Démarche en double", "SOCIETE");
        String body = json.writeValueAsString(Map.of("title", "Démarche en double", "authority", "RNE",
                "projectType", "SOCIETE"));
        mvc.perform(post("/api/procedures").with(admin()).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void unknownProcedureIs404() throws Exception {
        mvc.perform(get("/api/procedures/999999").with(user("lecteur"))).andExpect(status().isNotFound());
    }

    // ---------------------------------------------------------------- suivi

    @Test
    void startTrackingCreatesInProgressTracking() throws Exception {
        long procedure = procedureId("Démarche suivie", "SOCIETE");
        String body = json.writeValueAsString(Map.of("projectId", 42, "procedureId", procedure));

        mvc.perform(post("/api/trackings").with(user("suiveur")).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.projectId").value(42))
                .andExpect(jsonPath("$.procedureId").value(procedure))
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.startedAt").isNotEmpty())
                .andExpect(jsonPath("$.completedAt").value(org.hamcrest.Matchers.nullValue()));
    }

    @Test
    void trackingUnknownProcedureIs404() throws Exception {
        String body = json.writeValueAsString(Map.of("projectId", 43, "procedureId", 999999));
        mvc.perform(post("/api/trackings").with(user("suiveur")).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isNotFound());
    }

    @Test
    void invalidTrackingRequestIs400() throws Exception {
        String body = json.writeValueAsString(Map.of("projectId", 44));
        mvc.perform(post("/api/trackings").with(user("suiveur")).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
    }

    @Test
    void trackingTheSameProcedureTwiceIs409() throws Exception {
        long procedure = procedureId("Démarche suivie deux fois", "SOCIETE");
        startTracking(45, procedure, "suiveur");
        String body = json.writeValueAsString(Map.of("projectId", 45, "procedureId", procedure));
        mvc.perform(post("/api/trackings").with(user("suiveur")).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict());
    }

    @Test
    void startingTrackingOnSomeoneElsesProjectIs404() throws Exception {
        long procedure = procedureId("Démarche projet d'autrui", "SOCIETE");
        doThrow(forbidden()).when(roadmap).requireProject(60L);
        String body = json.writeValueAsString(Map.of("projectId", 60, "procedureId", procedure));

        mvc.perform(post("/api/trackings").with(user("intrus")).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Content-Type",
                        org.hamcrest.Matchers.containsString("problem+json")));

        // Aucun suivi n'a été créé pour ce projet.
        assertThat(trackings.findByProjectIdOrderByIdAsc(60L)).isEmpty();
        verify(roadmap, times(1)).requireProject(60L);
    }

    @Test
    void startingTrackingOnUnknownProjectIs404() throws Exception {
        long procedure = procedureId("Démarche projet inconnu", "SOCIETE");
        doThrow(notFound()).when(roadmap).requireProject(59L);
        String body = json.writeValueAsString(Map.of("projectId", 59, "procedureId", procedure));

        mvc.perform(post("/api/trackings").with(user("suiveur")).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isNotFound());
    }

    @Test
    void startingTrackingWhenRoadmapIsDownIs503() throws Exception {
        long procedure = procedureId("Démarche roadmap en panne", "SOCIETE");
        doThrow(roadmapDown()).when(roadmap).requireProject(58L);
        String body = json.writeValueAsString(Map.of("projectId", 58, "procedureId", procedure));

        mvc.perform(post("/api/trackings").with(user("suiveur")).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().string("Content-Type",
                        org.hamcrest.Matchers.containsString("problem+json")));
    }

    @Test
    void listTrackingsReturnsOnlyTheProjectTrackings() throws Exception {
        long procedureA = procedureId("Démarche liste A", "SOCIETE");
        long procedureB = procedureId("Démarche liste B", "SOCIETE");
        long first = startTracking(61, procedureA, "suiveur");
        long second = startTracking(61, procedureB, "suiveur");
        startTracking(62, procedureA, "suiveur");

        mvc.perform(get("/api/trackings?projectId=61").with(user("suiveur")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(first))
                .andExpect(jsonPath("$[0].projectId").value(61))
                .andExpect(jsonPath("$[0].status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$[1].id").value(second));

        verify(roadmap, times(3)).requireProject(61L);
    }

    @Test
    void listTrackingsRequiresProjectAccess() throws Exception {
        doThrow(forbidden()).when(roadmap).requireProject(63L);

        mvc.perform(get("/api/trackings?projectId=63").with(user("intrus")))
                .andExpect(status().isNotFound());

        doThrow(roadmapDown()).when(roadmap).requireProject(64L);
        mvc.perform(get("/api/trackings?projectId=64").with(user("intrus")))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void listTrackingsWithoutProjectIdIs400() throws Exception {
        mvc.perform(get("/api/trackings").with(user("suiveur"))).andExpect(status().isBadRequest());
    }

    @Test
    void projectDeletedErasesTheProjectTrackingsIdempotently() throws Exception {
        long procedure = procedureId("Démarche supprimée avec le projet", "SOCIETE");
        startTracking(65, procedure, "suiveur");
        startTracking(65, procedureId("Seconde démarche supprimée", "SOCIETE"), "suiveur");
        startTracking(66, procedure, "suiveur");

        assertThat(service.deleteProjectData(65L)).isEqualTo(2);
        assertThat(service.deleteProjectData(65L)).isZero();

        mvc.perform(get("/api/trackings?projectId=65").with(user("suiveur")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(get("/api/trackings?projectId=66").with(user("suiveur")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void someoneElsesTrackingCannotBeUpdated() throws Exception {
        long procedure = procedureId("Démarche privée", "SOCIETE");
        long tracking = startTracking(46, procedure, "proprietaire");

        mvc.perform(patch("/api/trackings/" + tracking + "/status").with(user("intrus"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanUpdateSomeoneElsesTracking() throws Exception {
        long procedure = procedureId("Démarche administrée", "SOCIETE");
        long tracking = startTracking(47, procedure, "proprietaire");

        mvc.perform(patch("/api/trackings/" + tracking + "/status").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void unknownTrackingIs404() throws Exception {
        mvc.perform(patch("/api/trackings/999999/status").with(user("suiveur"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"COMPLETED\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void invalidStatusIs400() throws Exception {
        long procedure = procedureId("Démarche statut invalide", "SOCIETE");
        long tracking = startTracking(48, procedure, "suiveur");

        mvc.perform(patch("/api/trackings/" + tracking + "/status").with(user("suiveur"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"FINI\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void completingATrackingPublishesProcedureCompleted() throws Exception {
        long procedure = procedureId("Démarche terminée", "SOCIETE");
        long tracking = startTracking(49, procedure, "suiveur");

        JsonNode body = patchStatus(tracking, "COMPLETED", "suiveur");
        assertThat(body.get("status").asText()).isEqualTo("COMPLETED");
        assertThat(body.get("completedAt").isNull()).isFalse();

        ArgumentCaptor<DomainEvent> captor = ArgumentCaptor.forClass(DomainEvent.class);
        verify(publisher, times(1)).publishSafely(captor.capture());
        DomainEvent event = captor.getValue();
        assertThat(event.type()).isEqualTo("ProcedureCompleted");
        assertThat(event.source()).isEqualTo("legal-service");
        assertThat(event.data()).containsEntry("projectId", 49L).containsEntry("procedureId", procedure);
        assertThat(java.time.Instant.parse((String) event.data().get("completedAt")))
                .isEqualTo(java.time.Instant.parse(body.get("completedAt").asText()));
    }

    @Test
    void completingTwicePublishesTheEventOnlyOnce() throws Exception {
        long procedure = procedureId("Démarche terminée deux fois", "SOCIETE");
        long tracking = startTracking(50, procedure, "suiveur");

        patchStatus(tracking, "COMPLETED", "suiveur");
        patchStatus(tracking, "COMPLETED", "suiveur");

        verify(publisher, times(1)).publishSafely(org.mockito.ArgumentMatchers.any(DomainEvent.class));
    }

    @Test
    void goingBackToInProgressClearsCompletion() throws Exception {
        long procedure = procedureId("Démarche rouverte", "SOCIETE");
        long tracking = startTracking(51, procedure, "suiveur");

        patchStatus(tracking, "COMPLETED", "suiveur");
        JsonNode reopened = patchStatus(tracking, "IN_PROGRESS", "suiveur");

        assertThat(reopened.get("status").asText()).isEqualTo("IN_PROGRESS");
        assertThat(reopened.get("completedAt").isNull()).isTrue();
        verify(publisher, times(1)).publishSafely(org.mockito.ArgumentMatchers.any(DomainEvent.class));
    }
}

package com.entrepreneurtn.roadmap;

import com.entrepreneurtn.roadmap.client.FinanceClient;
import com.entrepreneurtn.roadmap.client.LegalClient;
import com.entrepreneurtn.roadmap.client.LegalClient.DocumentDto;
import com.entrepreneurtn.roadmap.client.LegalClient.ProcedureDto;
import com.entrepreneurtn.roadmap.messaging.DomainEvent;
import com.entrepreneurtn.roadmap.messaging.EventPublisher.ProjectDeletedEvent;
import com.entrepreneurtn.roadmap.service.RoadmapService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@RecordApplicationEvents
class RoadmapApiTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired RoadmapService service;
    @Autowired ApplicationEvents applicationEvents;
    @MockitoBean LegalClient legal;
    @MockitoBean FinanceClient finance;

    static RequestPostProcessor user(String sub) {
        return jwt().jwt(j -> j.subject(sub).claim("preferred_username", sub))
                .authorities(new SimpleGrantedAuthority("ROLE_ENTREPRENEUR"));
    }

    static RequestPostProcessor admin() {
        return jwt().jwt(j -> j.subject("admin-1")).authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    @BeforeEach
    void legalCatalogue() {
        when(legal.procedures(anyString())).thenReturn(List.of(
                new ProcedureDto(11L, "Dépôt des statuts et immatriculation au RNE", "desc", "RNE", 5,
                        List.of(new DocumentDto("Statuts notariés", true))),
                new ProcedureDto(12L, "Démarche spéciale du catalogue", "desc", "DGI", 3, List.of())));
    }

    private static final String CAFE = """
            {"name":"Café du port","sector":"Restauration","activity":"Café et pâtisseries pour les touristes",
             "region":"Sousse","projectType":"SOCIETE","legalForm":"SARL"}""";

    private JsonNode createProject(String owner, String body) throws Exception {
        String response = mvc.perform(post("/api/projects").with(user(owner)).contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.ownerId").value(owner))
                .andReturn().getResponse().getContentAsString();
        return json.readTree(response);
    }

    private long createProject(String owner) throws Exception {
        return createProject(owner, CAFE).get("id").asLong();
    }

    private JsonNode roadmap(long projectId, String owner) throws Exception {
        return json.readTree(mvc.perform(get("/api/projects/" + projectId + "/roadmap").with(user(owner)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private static JsonNode stepByCode(JsonNode roadmap, String code) {
        for (JsonNode s : roadmap.get("steps")) {
            if (code.equals(s.path("code").asText())) return s;
        }
        throw new AssertionError("Étape absente : " + code);
    }

    private static List<String> codes(JsonNode roadmap) {
        List<String> codes = new ArrayList<>();
        roadmap.get("steps").forEach(s -> codes.add(s.path("code").asText()));
        return codes;
    }

    private void setStatus(String owner, long stepId, String value) throws Exception {
        mvc.perform(patch("/api/steps/" + stepId + "/status").with(user(owner)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"" + value + "\"}")).andExpect(status().isOk());
    }

    // ------------------------------------------------------------- creation

    @Test
    void createBuildsATunisianCompanyRoadmapAdaptedToTheSector() throws Exception {
        JsonNode project = createProject("owner-a", CAFE);
        assertThat(project.get("legalForm").asText()).isEqualTo("SARL");
        assertThat(project.get("activity").asText()).isEqualTo("Café et pâtisseries pour les touristes");
        assertThat(project.get("detectedSectors").toString()).contains("Restauration et alimentation");

        JsonNode r = roadmap(project.get("id").asLong(), "owner-a");
        assertThat(r.get("progress").asInt()).isZero();
        assertThat(codes(r)).contains("C_OFFRE", "SO_DENOMINATION", "SO_CAPITAL", "SO_RNE", "SO_JORT",
                "RE_AUTORISATION", "RE_HYGIENE", "L_FACTURE", "L_CAMPAGNE", "LEGAL_PROC_12");
        assertThat(codes(r)).noneMatch(c -> c.startsWith("AE_") || c.startsWith("EI_"));

        JsonNode rne = stepByCode(r, "SO_RNE");
        assertThat(rne.get("refId").asLong()).isEqualTo(11L);
        assertThat(rne.get("phase").asText()).isEqualTo("CREATION");
        assertThat(rne.get("details").toString()).contains("Pièce à fournir : Statuts notariés");
        assertThat(rne.get("prerequisites").toString()).contains("SO_EXISTENCE");
        assertThat(rne.get("toVerify").asBoolean()).isTrue();
        assertThat(stepByCode(r, "C_OFFRE").get("details").toString()).contains("Café et pâtisseries pour les touristes");
    }

    @Test
    void anIndividualCanChooseTheAutoEntrepreneurStatus() throws Exception {
        long id = createProject("owner-ae", """
                {"name":"Studio","sector":"Graphisme","activity":"Logos et identité visuelle en freelance",
                 "projectType":"INDIVIDUEL","legalForm":"AUTO_ENTREPRENEUR"}""").get("id").asLong();
        List<String> codes = codes(roadmap(id, "owner-ae"));
        assertThat(codes).contains("AE_INSCRIPTION", "AE_PLAFOND", "NU_CONTRATS");
        assertThat(codes).noneMatch(c -> c.startsWith("SO_"));
    }

    @Test
    void withoutLegalFormTheDefaultIsReturnedAndAnIncompatibleOneIs400() throws Exception {
        JsonNode p = createProject("owner-b", "{\"name\":\"X\",\"sector\":\"Conseil\",\"projectType\":\"SOCIETE\"}");
        assertThat(p.get("legalForm").asText()).isEqualTo("SARL");
        mvc.perform(post("/api/projects").with(user("owner-b")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"X\",\"sector\":\"Conseil\",\"projectType\":\"INDIVIDUEL\",\"legalForm\":\"SARL\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("auto-entrepreneur")));
    }

    @Test
    void createStillWorksWhenLegalServiceIsDown() throws Exception {
        when(legal.procedures(anyString())).thenThrow(new RuntimeException("legal-service injoignable"));
        long id = createProject("owner-c");
        JsonNode r = roadmap(id, "owner-c");
        assertThat(codes(r)).contains("SO_RNE").doesNotContain("LEGAL_PROC_12");
        assertThat(stepByCode(r, "SO_RNE").get("refId").isNull()).isTrue();
    }

    @Test
    void validationAuthenticationAndAccessRules() throws Exception {
        mvc.perform(post("/api/projects").with(user("owner-a")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sector\":\"Commerce\",\"projectType\":\"SOCIETE\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Content-Type", org.hamcrest.Matchers.containsString("problem+json")));
        mvc.perform(get("/api/projects")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/projects/999999").with(user("owner-a"))).andExpect(status().isNotFound());
        long id = createProject("owner-d");
        mvc.perform(get("/api/projects/" + id).with(user("intrus"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/projects/" + id).with(admin())).andExpect(status().isOk());
        mvc.perform(get("/api/projects").with(user("owner-d")))
                .andExpect(jsonPath("$[?(@.ownerId != 'owner-d')]").isEmpty());
    }

    // ------------------------------------------------------------- modification, regeneration, suppression

    @Test
    void updateChangesTheProjectButNotTheRoadmapUntilRegenerated() throws Exception {
        long id = createProject("owner-e");
        int before = roadmap(id, "owner-e").get("steps").size();
        String webAgency = """
                {"name":"Agence Web","sector":"Développement web","activity":"Sites et applications pour PME",
                 "region":"Tunis","projectType":"SOCIETE","legalForm":"SUARL"}""";
        mvc.perform(put("/api/projects/" + id).with(user("intrus")).contentType(MediaType.APPLICATION_JSON).content(webAgency))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/projects/" + id).with(user("owner-e")).contentType(MediaType.APPLICATION_JSON).content(webAgency))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Agence Web"))
                .andExpect(jsonPath("$.legalForm").value("SUARL"))
                .andExpect(jsonPath("$.detectedSectors[0]").value("Numérique et services intellectuels"));
        assertThat(roadmap(id, "owner-e").get("steps").size()).isEqualTo(before);
    }

    @Test
    void regenerateKeepsStatusesAddsNewStepsAndOnlyRemovesUntouchedOnes() throws Exception {
        long id = createProject("owner-f");
        JsonNode r = roadmap(id, "owner-f");
        setStatus("owner-f", stepByCode(r, "C_OFFRE").get("id").asLong(), "DONE");
        setStatus("owner-f", stepByCode(r, "RE_HYGIENE").get("id").asLong(), "IN_PROGRESS");

        mvc.perform(put("/api/projects/" + id).with(user("owner-f")).contentType(MediaType.APPLICATION_JSON).content("""
                {"name":"Agence Web","sector":"Développement web","projectType":"SOCIETE","legalForm":"SARL"}"""))
                .andExpect(status().isOk());
        JsonNode result = json.readTree(mvc.perform(post("/api/projects/" + id + "/roadmap/regenerate").with(user("owner-f")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());

        assertThat(result.get("added").asInt()).isPositive();
        assertThat(result.get("removed").asInt()).isPositive();
        JsonNode after = result.get("roadmap");
        assertThat(codes(after)).contains("NU_CONTRATS", "NU_PORTFOLIO").doesNotContain("RE_AUTORISATION", "RE_VISIBILITE");
        assertThat(stepByCode(after, "C_OFFRE").get("status").asText()).isEqualTo("DONE");
        assertThat(stepByCode(after, "RE_HYGIENE").get("status").asText()).isEqualTo("IN_PROGRESS");   // commencee : gardee
    }

    @Test
    void deleteRemovesTheProjectAndAnnouncesIt() throws Exception {
        long id = createProject("owner-g");
        mvc.perform(delete("/api/projects/" + id).with(user("intrus"))).andExpect(status().isForbidden());
        mvc.perform(delete("/api/projects/" + id).with(user("owner-g"))).andExpect(status().isNoContent());
        mvc.perform(get("/api/projects/" + id).with(user("owner-g"))).andExpect(status().isNotFound());
        mvc.perform(get("/api/projects/" + id + "/roadmap").with(user("owner-g"))).andExpect(status().isNotFound());
        assertThat(applicationEvents.stream(ProjectDeletedEvent.class))
                .anySatisfy(e -> assertThat(e.projectId()).isEqualTo(id));
    }

    // ------------------------------------------------------------- etapes et tableau de bord

    @Test
    void changingAStepStatusUpdatesProgressAndInvalidStatusIs400() throws Exception {
        long id = createProject("owner-h");
        JsonNode r = roadmap(id, "owner-h");
        int total = r.get("steps").size();
        long stepId = r.get("steps").get(0).get("id").asLong();
        setStatus("owner-h", stepId, "DONE");
        assertThat(roadmap(id, "owner-h").get("progress").asInt()).isEqualTo((int) Math.round(100.0 / total));
        mvc.perform(get("/api/projects/" + id + "/steps?status=DONE").with(user("owner-h")))
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(patch("/api/steps/" + stepId + "/status").with(user("owner-h")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"FINI\"}")).andExpect(status().isBadRequest());
    }

    @Test
    void dashboardIncludesFinanceSummaryAndDegradesWhenFinanceIsDown() throws Exception {
        long id = createProject("owner-i");
        when(finance.summary(anyLong())).thenReturn(new FinanceClient.SummaryDto(
                new BigDecimal("1000.000"), new BigDecimal("400.000"), new BigDecimal("600.000")));
        mvc.perform(get("/api/projects/" + id + "/dashboard").with(user("owner-i")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.financeAvailable").value(true))
                .andExpect(jsonPath("$.finance.balance").value(600.0))
                .andExpect(jsonPath("$.project.detectedSectors[0]").value("Restauration et alimentation"));
        when(finance.summary(anyLong())).thenThrow(new RuntimeException("finance-service injoignable"));
        mvc.perform(get("/api/projects/" + id + "/dashboard").with(user("owner-i")))
                .andExpect(jsonPath("$.financeAvailable").value(false));
    }

    // ------------------------------------------------------------- evenements (asynchrone)

    private static DomainEvent event(String id, String type, Map<String, Object> data) {
        return new DomainEvent(id, type, "test", Instant.now(), data);
    }

    @Test
    void procedureCompletedMarksTheLinkedLegalStepDone() throws Exception {
        long id = createProject("owner-j");
        service.handleEvent(event("e-1", "ProcedureCompleted", Map.of("projectId", id, "procedureId", 11)));
        JsonNode r = roadmap(id, "owner-j");
        assertThat(stepByCode(r, "SO_RNE").get("status").asText()).isEqualTo("DONE");
        assertThat(stepByCode(r, "SO_JORT").get("status").asText()).isEqualTo("TODO");
    }

    @Test
    void invoiceAndCampaignCompleteTheirOwnStepsAndAreIdempotent() throws Exception {
        long id = createProject("owner-k");
        DomainEvent invoice = event("e-2", "InvoiceIssued", Map.of("projectId", id, "invoiceId", 1));
        service.handleEvent(invoice);
        service.handleEvent(invoice);
        service.handleEvent(event("e-3", "CampaignLaunched", Map.of("projectId", id, "campaignId", 7)));
        JsonNode r = roadmap(id, "owner-k");
        assertThat(stepByCode(r, "L_FACTURE").get("status").asText()).isEqualTo("DONE");
        assertThat(stepByCode(r, "L_CAMPAGNE").get("status").asText()).isEqualTo("DONE");
        assertThat(stepByCode(r, "C_BUDGET").get("status").asText()).isEqualTo("TODO");   // plus « la premiere etape finance »
        long done = 0;
        for (JsonNode s : r.get("steps")) if (s.get("status").asText().equals("DONE")) done++;
        assertThat(done).isEqualTo(2);
    }

    @Test
    void malformedOrUnknownEventsAreIgnoredWithoutError() {
        service.handleEvent(event("e-5", "InvoiceIssued", Map.of("projectId", 424242)));
        service.handleEvent(event("e-6", "InvoiceIssued", Map.of("autre", "chose")));
        service.handleEvent(event(null, "InvoiceIssued", Map.of()));
        service.handleEvent(event("e-7", "TypeInconnu", Map.of("projectId", 1)));
    }
}

package com.entrepreneurtn.roadmap;

import com.entrepreneurtn.roadmap.client.FinanceClient;
import com.entrepreneurtn.roadmap.client.LegalClient;
import com.entrepreneurtn.roadmap.messaging.DomainEvent;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class RoadmapApiTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired RoadmapService service;
    @MockitoBean LegalClient legal;
    @MockitoBean FinanceClient finance;

    static RequestPostProcessor user(String sub) {
        return jwt().jwt(j -> j.subject(sub).claim("preferred_username", sub))
                .authorities(new SimpleGrantedAuthority("ROLE_ENTREPRENEUR"));
    }

    static RequestPostProcessor admin() {
        return jwt().jwt(j -> j.subject("admin-1"))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    @BeforeEach
    void legalCatalogue() {
        when(legal.procedures(anyString())).thenReturn(List.of(
                new LegalClient.ProcedureDto(11L, "Immatriculation au RNE", "desc", "RNE", 5),
                new LegalClient.ProcedureDto(12L, "Déclaration fiscale", "desc", "DGI", 3)));
    }

    private long createProject(String owner) throws Exception {
        String body = mvc.perform(post("/api/projects").with(user(owner)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Ma boutique\",\"sector\":\"Commerce\",\"region\":\"Tunis\",\"projectType\":\"SOCIETE\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.ownerId").value(owner))
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("id").asLong();
    }

    private JsonNode roadmap(long projectId, String owner) throws Exception {
        return json.readTree(mvc.perform(get("/api/projects/" + projectId + "/roadmap").with(user(owner)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    @Test
    void createGeneratesRoadmapFromLegalCatalogueAndFixedSteps() throws Exception {
        long id = createProject("owner-a");
        JsonNode r = roadmap(id, "owner-a");
        // 2 démarches legales + 2 etapes finance + 1 marketing
        org.assertj.core.api.Assertions.assertThat(r.get("steps")).hasSize(5);
        org.assertj.core.api.Assertions.assertThat(r.get("progress").asInt()).isZero();
        org.assertj.core.api.Assertions.assertThat(r.get("steps").get(0).get("domain").asText()).isEqualTo("LEGAL");
        org.assertj.core.api.Assertions.assertThat(r.get("steps").get(0).get("refId").asLong()).isEqualTo(11L);
    }

    @Test
    void createStillWorksWhenLegalServiceIsDown() throws Exception {
        when(legal.procedures(anyString())).thenThrow(new RuntimeException("legal-service injoignable"));
        long id = createProject("owner-b");
        org.assertj.core.api.Assertions.assertThat(roadmap(id, "owner-b").get("steps")).hasSize(3);
    }

    @Test
    void validationErrorIs400ProblemJson() throws Exception {
        mvc.perform(post("/api/projects").with(user("owner-a")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sector\":\"Commerce\",\"projectType\":\"SOCIETE\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Content-Type", org.hamcrest.Matchers.containsString("problem+json")));
    }

    @Test
    void withoutTokenIs401() throws Exception {
        mvc.perform(get("/api/projects")).andExpect(status().isUnauthorized());
    }

    @Test
    void unknownProjectIs404() throws Exception {
        mvc.perform(get("/api/projects/999999").with(user("owner-a"))).andExpect(status().isNotFound());
    }

    @Test
    void someoneElsesProjectIs403ButAdminCanRead() throws Exception {
        long id = createProject("owner-c");
        mvc.perform(get("/api/projects/" + id).with(user("intrus"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/projects/" + id).with(admin())).andExpect(status().isOk());
    }

    @Test
    void mineListsOnlyMyProjects() throws Exception {
        createProject("owner-d");
        createProject("owner-e");
        mvc.perform(get("/api/projects").with(user("owner-d")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.ownerId != 'owner-d')]").isEmpty());
    }

    @Test
    void changingAStepStatusUpdatesProgress() throws Exception {
        long id = createProject("owner-f");
        long stepId = roadmap(id, "owner-f").get("steps").get(0).get("id").asLong();
        mvc.perform(patch("/api/steps/" + stepId + "/status").with(user("owner-f")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"DONE\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("DONE"));
        org.assertj.core.api.Assertions.assertThat(roadmap(id, "owner-f").get("progress").asInt()).isEqualTo(20);
        mvc.perform(get("/api/projects/" + id + "/steps?status=DONE").with(user("owner-f")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void invalidStepStatusIs400() throws Exception {
        long id = createProject("owner-g");
        long stepId = roadmap(id, "owner-g").get("steps").get(0).get("id").asLong();
        mvc.perform(patch("/api/steps/" + stepId + "/status").with(user("owner-g")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"FINI\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void dashboardIncludesFinanceSummaryAndDegradesWhenFinanceIsDown() throws Exception {
        long id = createProject("owner-h");
        when(finance.summary(anyLong())).thenReturn(
                new FinanceClient.SummaryDto(new BigDecimal("1000.000"), new BigDecimal("400.000"), new BigDecimal("600.000")));
        mvc.perform(get("/api/projects/" + id + "/dashboard").with(user("owner-h")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.financeAvailable").value(true))
                .andExpect(jsonPath("$.finance.balance").value(600.0))
                .andExpect(jsonPath("$.byDomain.LEGAL.total").value(2));

        when(finance.summary(anyLong())).thenThrow(new RuntimeException("finance-service injoignable"));
        mvc.perform(get("/api/projects/" + id + "/dashboard").with(user("owner-h")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.financeAvailable").value(false));
    }

    // ------------------------------------------------------------- evenements (asynchrone)

    private static DomainEvent event(String id, String type, Map<String, Object> data) {
        return new DomainEvent(id, type, "test", Instant.now(), data);
    }

    @Test
    void procedureCompletedMarksTheMatchingLegalStepDone() throws Exception {
        long id = createProject("owner-i");
        service.handleEvent(event("e-1", "ProcedureCompleted", Map.of("projectId", id, "procedureId", 12)));
        JsonNode r = roadmap(id, "owner-i");
        org.assertj.core.api.Assertions.assertThat(r.get("steps").get(1).get("status").asText()).isEqualTo("DONE");
        org.assertj.core.api.Assertions.assertThat(r.get("steps").get(0).get("status").asText()).isEqualTo("TODO");
    }

    @Test
    void invoiceIssuedIsIdempotent() throws Exception {
        long id = createProject("owner-j");
        DomainEvent e = event("e-2", "InvoiceIssued", Map.of("projectId", id, "invoiceId", 1));
        service.handleEvent(e);
        service.handleEvent(e); // meme evenement rejoue : sans effet
        long done = 0;
        for (JsonNode s : roadmap(id, "owner-j").get("steps")) {
            if (s.get("status").asText().equals("DONE")) done++;
        }
        org.assertj.core.api.Assertions.assertThat(done).isEqualTo(1);
        service.handleEvent(event("e-3", "InvoiceIssued", Map.of("projectId", id, "invoiceId", 2)));
        org.assertj.core.api.Assertions.assertThat(roadmap(id, "owner-j").get("progress").asInt()).isEqualTo(40);
    }

    @Test
    void campaignLaunchedMarksMarketingStep() throws Exception {
        long id = createProject("owner-k");
        service.handleEvent(event("e-4", "CampaignLaunched", Map.of("projectId", id, "campaignId", 7)));
        org.assertj.core.api.Assertions.assertThat(roadmap(id, "owner-k").get("progress").asInt()).isEqualTo(20);
    }

    @Test
    void malformedOrUnknownEventsAreIgnoredWithoutError() {
        service.handleEvent(event("e-5", "InvoiceIssued", Map.of("projectId", 424242)));
        service.handleEvent(event("e-6", "InvoiceIssued", Map.of("autre", "chose")));
        service.handleEvent(event(null, "InvoiceIssued", Map.of()));
        service.handleEvent(event("e-7", "TypeInconnu", Map.of("projectId", 1)));
    }
}

package com.entrepreneurtn.marketing;

import com.entrepreneurtn.marketing.client.RoadmapClient;
import com.entrepreneurtn.marketing.domain.CampaignRepository;
import com.entrepreneurtn.marketing.domain.CompetitorRepository;
import com.entrepreneurtn.marketing.domain.PendingLaunchRepository;
import com.entrepreneurtn.marketing.domain.WatchEntryRepository;
import com.entrepreneurtn.marketing.messaging.EventPublisher;
import com.entrepreneurtn.marketing.service.MarketingService;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.FeignException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "app.messaging.enabled=true")
@AutoConfigureMockMvc
class MarketingApiTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired PendingLaunchRepository pendingLaunches;
    @Autowired CompetitorRepository competitors;
    @Autowired WatchEntryRepository watchEntries;
    @Autowired CampaignRepository campaigns;
    @Autowired MarketingService marketingService;

    @MockitoBean RoadmapClient roadmap;
    @MockitoBean EventPublisher publisher;

    @BeforeEach
    void cleanDatabase() {
        watchEntries.deleteAll();
        competitors.deleteAll();
        pendingLaunches.deleteAll();
        campaigns.deleteAll();
    }

    @Test
    void createsAndListsCompetitorAndWatchEntry() throws Exception {
        String result = mvc.perform(post("/api/competitors").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"projectId":17,"name":"Concurrent","website":"https://example.com"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.projectId").value(17))
                .andReturn().getResponse().getContentAsString();
        long id = mapper.readTree(result).get("id").asLong();

        mvc.perform(get("/api/projects/17/competitors").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id));
        mvc.perform(post("/api/competitors/{id}/watch-entries", id).with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Nouvelle offre","observedAt":"2026-11-28"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.competitorId").value(id));
        mvc.perform(get("/api/competitors/{id}/watch-entries", id).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].observedAt").value("2026-11-28"));
    }

    @Test
    void requiresJwtAndReturnsProblemDetails() throws Exception {
        mvc.perform(get("/api/projects/17/campaigns"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));
        mvc.perform(post("/api/campaigns").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        mvc.perform(get("/api/competitors/99999/watch-entries").with(jwt()))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void createsCampaignAndQueuesExactlyOneLaunchAcrossRepeatedActivation() throws Exception {
        String result = mvc.perform(post("/api/campaigns").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"projectId":42,"channel":"EMAIL","objective":"Lancement","budget":60.125}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.budget").value(60.125))
                .andReturn().getResponse().getContentAsString();
        verify(roadmap).requireProject(42L);
        long id = mapper.readTree(result).get("id").asLong();

        mvc.perform(patch("/api/campaigns/{id}/status", id).with(jwt())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"status":"DONE"}
                                """))
                .andExpect(status().isConflict());
        for (int attempt = 0; attempt < 2; attempt++) {
            mvc.perform(patch("/api/campaigns/{id}/status", id).with(jwt())
                            .contentType(MediaType.APPLICATION_JSON).content("""
                                    {"status":"ACTIVE"}
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("ACTIVE"));
        }
        mvc.perform(get("/api/projects/42/campaigns").param("status", "ACTIVE").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(id));
        mvc.perform(get("/api/projects/42/campaigns").param("status", "DRAFT").with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        assertThat(pendingLaunches.findAll()).singleElement().satisfies(event -> {
            assertThat(event.getCampaignId()).isEqualTo(id);
            assertThat(event.getProjectId()).isEqualTo(42L);
        });
    }

    @Test
    void mapsRoadmapAccessAndAvailabilityFailures() throws Exception {
        doThrow(mock(FeignException.Forbidden.class)).when(roadmap).requireProject(91L);
        doThrow(mock(FeignException.ServiceUnavailable.class)).when(roadmap).requireProject(92L);

        mvc.perform(get("/api/projects/91/competitors").with(jwt()))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/campaigns").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"projectId":92,"channel":"SOCIAL","objective":"Visibilité"}
                                """))
                .andExpect(status().isServiceUnavailable())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
    }

    @Test
    void rejectsCampaignWithEndBeforeStart() throws Exception {
        mvc.perform(post("/api/campaigns").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"projectId":42,"channel":"EMAIL","objective":"Lancement",
                                 "startDate":"2026-12-10","endDate":"2026-12-09"}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void ordersWatchEntriesNewestFirstAndValidatesUrlSchemes() throws Exception {
        String result = mvc.perform(post("/api/competitors").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"projectId":55,"name":"  Studio A  ","website":"  "}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Studio A"))
                .andExpect(jsonPath("$.website").isEmpty())
                .andReturn().getResponse().getContentAsString();
        long compId = mapper.readTree(result).get("id").asLong();

        mvc.perform(post("/api/competitors").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"projectId":55,"name":"Bad","website":"javascript:alert(1)"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        mvc.perform(post("/api/competitors/{id}/watch-entries", compId).with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Bad URL","sourceUrl":"javascript:alert(1)"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));

        mvc.perform(post("/api/competitors/{id}/watch-entries", compId).with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Sans date"}
                                """))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/competitors/{id}/watch-entries", compId).with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Ancienne","observedAt":"2026-01-10"}
                                """))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/competitors/{id}/watch-entries", compId).with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Récente","observedAt":"2026-12-01","sourceUrl":"https://example.tn/news"}
                                """))
                .andExpect(status().isCreated());

        mvc.perform(get("/api/competitors/{id}/watch-entries", compId).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Récente"))
                .andExpect(jsonPath("$[1].title").value("Ancienne"))
                .andExpect(jsonPath("$[2].title").value("Sans date"));
    }

    @Test
    void enforcesDoneTerminalStateAndBudgetValidation() throws Exception {
        mvc.perform(post("/api/campaigns").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"projectId":77,"channel":"SOCIAL","objective":"Test","budget":-5}
                                """))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/campaigns").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"projectId":77,"channel":"SOCIAL","objective":"Test","budget":10.1234}
                                """))
                .andExpect(status().isBadRequest());

        String result = mvc.perform(post("/api/campaigns").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"projectId":77,"channel":"EVENT","objective":"Salon","budget":100.500}
                                """))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long id = mapper.readTree(result).get("id").asLong();

        mvc.perform(patch("/api/campaigns/{id}/status", id).with(jwt())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"status":"ACTIVE"}
                                """))
                .andExpect(status().isOk());
        mvc.perform(patch("/api/campaigns/{id}/status", id).with(jwt())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"status":"DRAFT"}
                                """))
                .andExpect(status().isConflict());
        mvc.perform(patch("/api/campaigns/{id}/status", id).with(jwt())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"status":"DONE"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"));
        mvc.perform(patch("/api/campaigns/{id}/status", id).with(jwt())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"status":"ACTIVE"}
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void deletesOnlyTargetProjectData() throws Exception {
        String compA = mvc.perform(post("/api/competitors").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"projectId":201,"name":"Comp A"}
                                """))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long compAId = mapper.readTree(compA).get("id").asLong();
        mvc.perform(post("/api/competitors/{id}/watch-entries", compAId).with(jwt())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"title":"Watch A"}
                                """))
                .andExpect(status().isCreated());
        String campA = mvc.perform(post("/api/campaigns").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"projectId":201,"channel":"EMAIL","objective":"Camp A"}
                                """))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long campAId = mapper.readTree(campA).get("id").asLong();
        mvc.perform(patch("/api/campaigns/{id}/status", campAId).with(jwt())
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"status":"ACTIVE"}
                                """))
                .andExpect(status().isOk());

        mvc.perform(post("/api/competitors").with(jwt()).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"projectId":202,"name":"Comp B"}
                                """))
                .andExpect(status().isCreated());

        marketingService.deleteProjectData(201L);

        assertThat(competitors.findByProjectIdOrderById(201L)).isEmpty();
        assertThat(watchEntries.findByCompetitorIdNewestFirst(compAId)).isEmpty();
        assertThat(campaigns.findByProjectIdOrderById(201L)).isEmpty();
        assertThat(pendingLaunches.findAll()).noneMatch(p -> p.getProjectId().equals(201L));
        assertThat(competitors.findByProjectIdOrderById(202L)).hasSize(1);
    }
}

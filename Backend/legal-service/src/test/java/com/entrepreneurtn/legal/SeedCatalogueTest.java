package com.entrepreneurtn.legal;

import com.entrepreneurtn.legal.domain.ProcedureRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Contexte séparé avec le catalogue pré-rempli : vérifie que les démarches SOCIETE attendues
 * par roadmap-service existent, et que le seed est idempotent (relancé au démarrage suivant).
 */
@SpringBootTest(properties = {
        "app.seed.enabled=true",
        "spring.datasource.url=jdbc:h2:mem:legalseed;MODE=MySQL"
})
@AutoConfigureMockMvc
class SeedCatalogueTest {

    @Autowired org.springframework.test.web.servlet.MockMvc mvc;
    @Autowired ProcedureRepository procedures;
    @Autowired CommandLineRunner seedCatalogue;

    @Test
    void seedCreatesTheCatalogueOnce() throws Exception {
        assertThat(procedures.count()).isEqualTo(8);

        mvc.perform(get("/api/procedures?projectType=SOCIETE").with(jwt().jwt(j -> j.subject("lecteur"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(4))
                .andExpect(jsonPath("$[?(@.projectType != 'SOCIETE')]").isEmpty())
                .andExpect(jsonPath("$[0].documents").isNotEmpty());

        seedCatalogue.run();
        assertThat(procedures.count()).isEqualTo(8);
    }
}

package com.entrepreneurtn.template;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class TemplateControllerTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void withoutTokenIs401() throws Exception {
        mvc.perform(get("/api/template/ping")).andExpect(status().isUnauthorized());
    }

    @Test
    void pingReturnsIdentityAndRolesFromJwt() throws Exception {
        mvc.perform(get("/api/template/ping").with(jwt()
                        .jwt(j -> j.subject("user-1").claim("preferred_username", "badis")
                                .claim("realm_access", java.util.Map.of("roles", java.util.List.of("ENTREPRENEUR"))))
                        .authorities(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_ENTREPRENEUR"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").value("user-1"))
                .andExpect(jsonPath("$.username").value("badis"))
                .andExpect(jsonPath("$.roles[0]").value("ROLE_ENTREPRENEUR"));
    }

    @Test
    void eventsAre503WhileMessagingIsDisabled() throws Exception {
        mvc.perform(post("/api/template/events").with(jwt()).contentType("application/json").content("{}"))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void swaggerDocsArePublic() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }
}

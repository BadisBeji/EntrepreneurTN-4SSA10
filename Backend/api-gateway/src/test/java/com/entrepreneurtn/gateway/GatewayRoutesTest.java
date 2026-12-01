package com.entrepreneurtn.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Sans Eureka ni Keycloak : on verifie le routage declare et la protection par JWT. */
@SpringBootTest(properties = "eureka.client.enabled=false")
@AutoConfigureWebTestClient
class GatewayRoutesTest {

    @Autowired
    private RouteLocator routeLocator;

    @Autowired
    private WebTestClient client;

    @Test
    void everyServiceHasADynamicRoute() {
        List<Route> routes = routeLocator.getRoutes().collectList().block();
        assertThat(routes).extracting(Route::getId).contains(
                "roadmap-service", "legal-service", "finance-service", "marketing-service", "supplier-service", "user-service");
        assertThat(routes).filteredOn(r -> r.getId().equals("roadmap-service"))
                .allSatisfy(r -> assertThat(r.getUri().toString()).isEqualTo("lb://roadmap-service"));
    }

    @Test
    void apiWithoutTokenIsRejected() {
        client.get().uri("/api/projects").exchange().expectStatus().isUnauthorized();
    }

    @Test
    void swaggerPortalIsPublic() {
        client.get().uri("/v3/api-docs/swagger-config").exchange().expectStatus().isOk();
    }

    @Test
    void registerAndLoginArePublicButTheRestOfUserServiceIsNot() {
        // Sans Eureka dans ce test, la route lb:// repond 503 : ce qui compte, c'est que ce ne soit PAS 401.
        for (String path : new String[]{"/api/auth/register", "/api/auth/login", "/api/auth/refresh"}) {
            client.post().uri(path).exchange().expectStatus().value(code -> assertThat(code).isNotEqualTo(401));
        }
        client.get().uri("/api/users/me").exchange().expectStatus().isUnauthorized();
        client.get().uri("/api/users").exchange().expectStatus().isUnauthorized();
    }
}

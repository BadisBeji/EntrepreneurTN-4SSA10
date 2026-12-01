package com.entrepreneurtn.legal.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Documentation Swagger. Le "serveur" annonce est la Gateway : depuis le portail unifie
 * (http://localhost:8888/swagger-ui.html), "Try it out" passe donc par la Gateway.
 * Bouton "Authorize" : coller le access_token Keycloak (voir Backend/keycloak/README.md).
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI openAPI(@Value("${spring.application.name}") String name,
                           @Value("${app.gateway-url:http://localhost:8888}") String gatewayUrl) {
        return new OpenAPI()
                .info(new Info().title(name).version("1.0")
                        .description("Catalogue des démarches légales, documents requis et suivi par projet"))
                .addServersItem(new Server().url(gatewayUrl).description("API Gateway"))
                .components(new Components().addSecuritySchemes("bearerAuth",
                        new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("bearerAuth"));
    }
}

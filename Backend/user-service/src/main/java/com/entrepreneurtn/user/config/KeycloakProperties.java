package com.entrepreneurtn.user.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Acces a Keycloak.
 * - login / refresh : realm applicatif + client public entrepreneurtn-client (comme Postman).
 * - creation et lecture des comptes : API d'administration, avec le compte admin du realm master
 *   (admin / admin dans le docker-compose : mot de passe de DEVELOPPEMENT, a surcharger par variable d'environnement).
 */
@ConfigurationProperties(prefix = "keycloak")
public record KeycloakProperties(String baseUrl, String realm, String clientId,
                                 String adminRealm, String adminClientId, String adminUsername, String adminPassword) {
}

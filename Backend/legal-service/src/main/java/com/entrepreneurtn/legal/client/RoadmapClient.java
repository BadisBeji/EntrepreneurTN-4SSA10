package com.entrepreneurtn.legal.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Appel synchrone a roadmap-service (adresse resolue par Eureka, jamais un port en dur).
 * Repond 200 si le projet existe et appartient a l'appelant (ou s'il est ADMIN), 403 ou 404 sinon.
 */
@FeignClient(name = "roadmap-service", configuration = FeignAuthConfig.class)
public interface RoadmapClient {

    @GetMapping("/api/projects/{id}")
    void requireProject(@PathVariable("id") Long id);
}

package com.entrepreneurtn.template.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.Map;

/**
 * Appel synchrone : le nom du service est resolu par Eureka (comme lb:// dans la Gateway).
 * Par defaut le template s'appelle lui-meme ; dans ton service, mets le nom du service cible
 * (ex. roadmap -> legal-service) et son endpoint.
 */
@FeignClient(name = "${app.peer-service:template-service}", configuration = FeignAuthConfig.class)
public interface PeerClient {

    @GetMapping("/api/template/ping")
    Map<String, Object> ping();
}

package com.entrepreneurtn.roadmap.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/** Appel SYNCHRONE a legal-service (nom Eureka). Les demarches legales du type de projet alimentent la feuille de route. */
@FeignClient(name = "legal-service", configuration = FeignAuthConfig.class)
public interface LegalClient {

    @GetMapping("/api/procedures")
    List<ProcedureDto> procedures(@RequestParam("projectType") String projectType);

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ProcedureDto(Long id, String title, String description, String authority, Integer estimatedDays) {
    }
}

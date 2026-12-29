package com.entrepreneurtn.funding.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "roadmap-service", configuration = FeignAuthConfig.class)
public interface RoadmapClient {
    @GetMapping("/api/projects/{id}")
    ProjectDto project(@PathVariable("id") Long id);

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ProjectDto(Long id, String name, String projectType, String sector, String ownerId) {}
}

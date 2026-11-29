package com.entrepreneurtn.marketing.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(name = "roadmap-service", configuration = FeignAuthConfig.class)
public interface RoadmapClient {

    @GetMapping("/api/projects/{id}")
    void requireProject(@PathVariable("id") Long id);
}

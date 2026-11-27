package com.entrepreneurtn.roadmap.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.math.BigDecimal;

/** Appel SYNCHRONE a finance-service : bilan affiche dans le tableau de bord du projet. */
@FeignClient(name = "finance-service", configuration = FeignAuthConfig.class)
public interface FinanceClient {

    @GetMapping("/api/projects/{id}/summary")
    SummaryDto summary(@PathVariable("id") Long projectId);

    @JsonIgnoreProperties(ignoreUnknown = true)
    record SummaryDto(BigDecimal totalIncome, BigDecimal totalExpense, BigDecimal balance) {
    }
}

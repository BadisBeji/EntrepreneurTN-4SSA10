package com.entrepreneurtn.marketing.web;

import com.entrepreneurtn.marketing.domain.Campaign;
import com.entrepreneurtn.marketing.service.MarketingService;
import com.entrepreneurtn.marketing.web.Dtos.CampaignRequest;
import com.entrepreneurtn.marketing.web.Dtos.CampaignResponse;
import com.entrepreneurtn.marketing.web.Dtos.CampaignStatusUpdate;
import com.entrepreneurtn.marketing.web.Dtos.CompetitorRequest;
import com.entrepreneurtn.marketing.web.Dtos.CompetitorResponse;
import com.entrepreneurtn.marketing.web.Dtos.WatchEntryRequest;
import com.entrepreneurtn.marketing.web.Dtos.WatchEntryResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class MarketingController {

    private final MarketingService service;

    public MarketingController(MarketingService service) {
        this.service = service;
    }

    @PostMapping("/competitors")
    @ResponseStatus(HttpStatus.CREATED)
    public CompetitorResponse createCompetitor(@Valid @RequestBody CompetitorRequest request) {
        return CompetitorResponse.of(service.createCompetitor(request));
    }

    @GetMapping("/projects/{id}/competitors")
    public List<CompetitorResponse> listCompetitors(@PathVariable Long id) {
        return service.listCompetitors(id).stream().map(CompetitorResponse::of).toList();
    }

    @PostMapping("/competitors/{id}/watch-entries")
    @ResponseStatus(HttpStatus.CREATED)
    public WatchEntryResponse createWatchEntry(@PathVariable Long id, @Valid @RequestBody WatchEntryRequest request) {
        return WatchEntryResponse.of(service.createWatchEntry(id, request));
    }

    @GetMapping("/competitors/{id}/watch-entries")
    public List<WatchEntryResponse> listWatchEntries(@PathVariable Long id) {
        return service.listWatchEntries(id).stream().map(WatchEntryResponse::of).toList();
    }

    @PostMapping("/campaigns")
    @ResponseStatus(HttpStatus.CREATED)
    public CampaignResponse createCampaign(@Valid @RequestBody CampaignRequest request) {
        return CampaignResponse.of(service.createCampaign(request));
    }

    @GetMapping("/projects/{id}/campaigns")
    public List<CampaignResponse> listCampaigns(@PathVariable Long id, @RequestParam(required = false) Campaign.Status status) {
        return service.listCampaigns(id, status).stream().map(CampaignResponse::of).toList();
    }

    @PatchMapping("/campaigns/{id}/status")
    public CampaignResponse changeStatus(@PathVariable Long id, @Valid @RequestBody CampaignStatusUpdate request) {
        return CampaignResponse.of(service.changeStatus(id, request.status()));
    }
}

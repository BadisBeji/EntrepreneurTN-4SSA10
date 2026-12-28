package com.entrepreneurtn.marketing.service;

import com.entrepreneurtn.marketing.client.RoadmapClient;
import com.entrepreneurtn.marketing.domain.Campaign;
import com.entrepreneurtn.marketing.domain.CampaignRepository;
import com.entrepreneurtn.marketing.domain.Competitor;
import com.entrepreneurtn.marketing.domain.CompetitorRepository;
import com.entrepreneurtn.marketing.domain.PendingLaunch;
import com.entrepreneurtn.marketing.domain.PendingLaunchRepository;
import com.entrepreneurtn.marketing.domain.WatchEntry;
import com.entrepreneurtn.marketing.domain.WatchEntryRepository;
import com.entrepreneurtn.marketing.web.Dtos.CampaignRequest;
import com.entrepreneurtn.marketing.web.Dtos.CompetitorRequest;
import com.entrepreneurtn.marketing.web.Dtos.WatchEntryRequest;
import feign.FeignException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class MarketingService {

    private final CompetitorRepository competitors;
    private final WatchEntryRepository watchEntries;
    private final CampaignRepository campaigns;
    private final PendingLaunchRepository pendingLaunches;
    private final RoadmapClient roadmap;
    private final boolean messagingEnabled;

    public MarketingService(CompetitorRepository competitors, WatchEntryRepository watchEntries,
                            CampaignRepository campaigns, PendingLaunchRepository pendingLaunches,
                            RoadmapClient roadmap, @Value("${app.messaging.enabled:false}") boolean messagingEnabled) {
        this.competitors = competitors;
        this.watchEntries = watchEntries;
        this.campaigns = campaigns;
        this.pendingLaunches = pendingLaunches;
        this.roadmap = roadmap;
        this.messagingEnabled = messagingEnabled;
    }

    public Competitor createCompetitor(CompetitorRequest request) {
        requireProject(request.projectId());
        return competitors.save(new Competitor(request.projectId(), request.name().trim(),
                trimToNull(request.website()), trimToNull(request.notes())));
    }

    public List<Competitor> listCompetitors(Long projectId) {
        requireProject(projectId);
        return competitors.findByProjectIdOrderById(projectId);
    }

    public WatchEntry createWatchEntry(Long competitorId, WatchEntryRequest request) {
        requireCompetitorAccess(competitorId);
        return watchEntries.save(new WatchEntry(competitorId, request.title().trim(),
                trimToNull(request.sourceUrl()), trimToNull(request.summary()), request.observedAt()));
    }

    public List<WatchEntry> listWatchEntries(Long competitorId) {
        requireCompetitorAccess(competitorId);
        return watchEntries.findByCompetitorIdNewestFirst(competitorId);
    }

    public Campaign createCampaign(CampaignRequest request) {
        if (request.startDate() != null && request.endDate() != null && request.endDate().isBefore(request.startDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La fin de campagne précède son début.");
        }
        requireProject(request.projectId());
        return campaigns.save(new Campaign(request.projectId(), request.channel(), request.objective().trim(),
                request.budget(), request.startDate(), request.endDate()));
    }

    public List<Campaign> listCampaigns(Long projectId, Campaign.Status status) {
        requireProject(projectId);
        if (status == null) {
            return campaigns.findByProjectIdOrderById(projectId);
        }
        return campaigns.findByProjectIdAndStatusOrderById(projectId, status);
    }

    @Transactional
    public Campaign changeStatus(Long id, Campaign.Status next) {
        Campaign campaign = campaigns.findForUpdateById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campagne introuvable."));
        requireProject(campaign.getProjectId());
        Campaign.Status current = campaign.getStatus();
        if (current == next) {
            return campaign;
        }
        boolean allowed = switch (current) {
            case DRAFT -> next == Campaign.Status.ACTIVE;
            case ACTIVE -> next == Campaign.Status.DONE;
            case DONE -> false;
        };
        if (!allowed) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Transition de statut impossible.");
        }
        campaign.changeStatus(next);
        if (next == Campaign.Status.ACTIVE && messagingEnabled) {
            pendingLaunches.save(new PendingLaunch(UUID.randomUUID().toString(), campaign.getProjectId(),
                    campaign.getId(), Instant.now()));
        }
        return campaign;
    }

    @Transactional
    public void deleteProjectData(Long projectId) {
        List<Long> competitorIds = competitors.findByProjectIdOrderById(projectId).stream()
                .map(Competitor::getId)
                .toList();
        if (!competitorIds.isEmpty()) {
            watchEntries.deleteByCompetitorIdIn(competitorIds);
        }
        competitors.deleteByProjectId(projectId);
        campaigns.deleteByProjectId(projectId);
        pendingLaunches.deleteByProjectId(projectId);
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private void requireCompetitorAccess(Long id) {
        Competitor competitor = competitors.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Concurrent introuvable."));
        requireProject(competitor.getProjectId());
    }

    private void requireProject(Long projectId) {
        try {
            roadmap.requireProject(projectId);
        } catch (FeignException.NotFound | FeignException.Forbidden ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Projet introuvable.");
        } catch (FeignException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "roadmap-service indisponible.", ex);
        }
    }
}

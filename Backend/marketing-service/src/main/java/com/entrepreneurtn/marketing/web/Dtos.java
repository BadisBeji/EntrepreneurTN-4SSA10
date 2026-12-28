package com.entrepreneurtn.marketing.web;

import com.entrepreneurtn.marketing.domain.Campaign;
import com.entrepreneurtn.marketing.domain.Competitor;
import com.entrepreneurtn.marketing.domain.WatchEntry;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public final class Dtos {

    private static final String OPTIONAL_HTTP_URL = "^\\s*$|^\\s*https?://\\S+\\s*$";

    private Dtos() {
    }

    public record CompetitorRequest(@NotNull @Positive Long projectId, @NotBlank @Size(max = 255) String name,
                                    @Size(max = 2048) @Pattern(regexp = OPTIONAL_HTTP_URL,
                                            message = "L'URL du site doit commencer par http:// ou https://") String website,
                                    @Size(max = 16000) String notes) {
    }

    public record CompetitorResponse(Long id, Long projectId, String name, String website, String notes) {
        public static CompetitorResponse of(Competitor competitor) {
            return new CompetitorResponse(competitor.getId(), competitor.getProjectId(), competitor.getName(),
                    competitor.getWebsite(), competitor.getNotes());
        }
    }

    public record WatchEntryRequest(@NotBlank @Size(max = 255) String title,
                                    @Size(max = 2048) @Pattern(regexp = OPTIONAL_HTTP_URL,
                                            message = "L'URL source doit commencer par http:// ou https://") String sourceUrl,
                                    @Size(max = 16000) String summary, LocalDate observedAt) {
    }

    public record WatchEntryResponse(Long id, Long competitorId, String title, String sourceUrl,
                                     String summary, LocalDate observedAt) {
        public static WatchEntryResponse of(WatchEntry entry) {
            return new WatchEntryResponse(entry.getId(), entry.getCompetitorId(), entry.getTitle(),
                    entry.getSourceUrl(), entry.getSummary(), entry.getObservedAt());
        }
    }

    public record CampaignRequest(@NotNull @Positive Long projectId, @NotNull Campaign.Channel channel,
                                  @NotBlank @Size(max = 16000) String objective,
                                  @PositiveOrZero @Digits(integer = 9, fraction = 3) BigDecimal budget,
                                  LocalDate startDate, LocalDate endDate) {
    }

    public record CampaignResponse(Long id, Long projectId, Campaign.Channel channel, String objective,
                                   BigDecimal budget, LocalDate startDate, LocalDate endDate, Campaign.Status status) {
        public static CampaignResponse of(Campaign campaign) {
            return new CampaignResponse(campaign.getId(), campaign.getProjectId(), campaign.getChannel(),
                    campaign.getObjective(), campaign.getBudget(), campaign.getStartDate(), campaign.getEndDate(),
                    campaign.getStatus());
        }
    }

    public record CampaignStatusUpdate(@NotNull Campaign.Status status) {
    }
}

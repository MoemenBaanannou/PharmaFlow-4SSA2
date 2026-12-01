package tn.esprit.pharmflow.campaignservice.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class CampaignStatsResponse {
    private long totalEvents;
    private long totalRegistrations;
    private double averageRating;
    private double completionRate;
}

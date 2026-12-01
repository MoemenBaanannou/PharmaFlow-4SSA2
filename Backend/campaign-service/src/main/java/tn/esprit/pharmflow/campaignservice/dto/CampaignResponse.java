package tn.esprit.pharmflow.campaignservice.dto;

import lombok.Builder;
import lombok.Data;
import tn.esprit.pharmflow.campaignservice.enums.CampaignStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
public class CampaignResponse {
    private String id;
    private String title;
    private String description;
    private String objective;
    private LocalDate startDate;
    private LocalDate endDate;
    private CampaignStatus status;
    private String targetAudience;
    private String createdBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

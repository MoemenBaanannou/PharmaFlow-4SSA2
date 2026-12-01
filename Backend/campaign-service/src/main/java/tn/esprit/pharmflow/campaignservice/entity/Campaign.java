package tn.esprit.pharmflow.campaignservice.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import tn.esprit.pharmflow.campaignservice.enums.CampaignStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "campaigns")
public class Campaign {
    @Id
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

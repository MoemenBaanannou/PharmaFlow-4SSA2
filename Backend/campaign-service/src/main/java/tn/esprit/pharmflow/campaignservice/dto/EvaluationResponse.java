package tn.esprit.pharmflow.campaignservice.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class EvaluationResponse {
    private String id;
    private String eventId;
    private String participantId;
    private int rating;
    private String comment;
    private LocalDateTime submittedAt;
}

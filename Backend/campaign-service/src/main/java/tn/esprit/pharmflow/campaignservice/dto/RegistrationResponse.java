package tn.esprit.pharmflow.campaignservice.dto;

import lombok.Builder;
import lombok.Data;
import tn.esprit.pharmflow.campaignservice.enums.RegistrationStatus;

import java.time.LocalDateTime;

@Data
@Builder
public class RegistrationResponse {
    private String id;
    private String eventId;
    private String participantId;
    private LocalDateTime registrationDate;
    private RegistrationStatus status;
    private LocalDateTime attendedAt;
}

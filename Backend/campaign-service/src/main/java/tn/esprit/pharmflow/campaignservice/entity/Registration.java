package tn.esprit.pharmflow.campaignservice.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import tn.esprit.pharmflow.campaignservice.enums.RegistrationStatus;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "registrations")
public class Registration {
    @Id
    private String id;
    private String eventId;
    private String participantId;
    private LocalDateTime registrationDate;
    private RegistrationStatus status;
    private LocalDateTime attendedAt;
}

package tn.esprit.pharmflow.campaignservice.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class RegistrationRequest {
    @NotBlank(message = "L'identifiant de l'événement est obligatoire")
    private String eventId;

    @NotBlank(message = "L'identifiant du participant est obligatoire")
    private String participantId;
}

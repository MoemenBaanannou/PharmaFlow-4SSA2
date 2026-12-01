package tn.esprit.pharmflow.campaignservice.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class EvaluationRequest {
    @NotBlank(message = "L'identifiant de l'événement est obligatoire")
    private String eventId;

    @NotBlank(message = "L'identifiant du participant est obligatoire")
    private String participantId;

    @Min(value = 1, message = "La note doit être comprise entre 1 et 5")
    @Max(value = 5, message = "La note doit être comprise entre 1 et 5")
    private int rating;

    private String comment;
}

package tn.esprit.pharmflow.campaignservice.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalTime;

@Data
public class EventRequest {
    @NotBlank(message = "L'identifiant de la campagne est obligatoire")
    private String campaignId;

    @NotBlank(message = "Le titre est obligatoire")
    private String title;

    private String description;

    @NotNull(message = "La date de l'événement est obligatoire")
    private LocalDate eventDate;

    @NotNull(message = "L'heure de début est obligatoire")
    private LocalTime startTime;

    @NotNull(message = "L'heure de fin est obligatoire")
    private LocalTime endTime;

    @NotBlank(message = "Le lieu est obligatoire")
    private String location;

    @Min(value = 1, message = "La capacité maximale doit être d'au moins 1")
    private int maxParticipants;
}

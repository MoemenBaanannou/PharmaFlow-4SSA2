package tn.esprit.pharmflow.emergencyservice.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record UpdateDemandeUrgenteRequest(
        @NotNull @Positive Long medicamentId,
        @NotNull @Positive Integer quantite) {
}

package tn.esprit.pharmflow.emergencyservice.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CreateDemandeUrgenteRequest(
        @NotNull @Positive Long medicamentId,
        @NotNull @Positive Long pharmacienUserId,
        @NotNull @Positive Integer quantite) {
}

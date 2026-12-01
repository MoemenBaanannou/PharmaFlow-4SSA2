package tn.esprit.pharmflow.emergencyservice.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record CreatePropositionFournisseurRequest(
        @NotNull @Positive Long fournisseurUserId,
        @NotNull @Positive Integer quantiteProposee,
        @NotNull @Positive @Digits(integer = 15, fraction = 4) BigDecimal prixUnitaire) {
}

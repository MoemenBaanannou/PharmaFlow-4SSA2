package tn.pharmaflow.supplier_service.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

public record UpdateOffreProduitRequest(
        @NotNull @PositiveOrZero Integer quantiteDisponible,
        @NotNull @Positive @Digits(integer = 15, fraction = 4) BigDecimal prixUnitaire) {
}

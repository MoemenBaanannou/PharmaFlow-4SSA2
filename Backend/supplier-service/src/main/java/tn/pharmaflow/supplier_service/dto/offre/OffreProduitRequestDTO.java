package tn.pharmaflow.supplier_service.dto.offre;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

public record OffreProduitRequestDTO(
        @NotNull @Positive Long medicamentIdExterne,
        @NotNull @Positive @Digits(integer = 15, fraction = 4) BigDecimal prixUnitaire,
        @NotBlank @Pattern(regexp = "[A-Z]{3}") String devise,
        @NotNull @PositiveOrZero Integer quantiteDisponible) {
}

package tn.pharmaflow.supplier_service.dto.reservation;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record ReservationOffreUpdateDTO(@NotNull @Positive Integer quantite) {
}

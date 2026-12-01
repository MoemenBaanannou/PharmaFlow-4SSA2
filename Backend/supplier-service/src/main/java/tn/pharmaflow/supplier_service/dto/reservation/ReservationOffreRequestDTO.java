package tn.pharmaflow.supplier_service.dto.reservation;

import java.time.LocalDateTime;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record ReservationOffreRequestDTO(@NotNull UUID offreId,
        @NotNull UUID commandeIdExterne, @NotNull @Positive Integer quantite,
        @NotBlank @Size(max = 128) String cleIdempotence,
        @NotNull LocalDateTime expireLe) {
}

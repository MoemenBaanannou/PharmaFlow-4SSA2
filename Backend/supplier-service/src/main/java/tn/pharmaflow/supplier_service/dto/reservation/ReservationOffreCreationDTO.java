package tn.pharmaflow.supplier_service.dto.reservation;

import java.time.LocalDateTime;
import java.util.UUID;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

// Creation imbriquee : offreId provient du chemin, pas d'un second champ JSON.
public record ReservationOffreCreationDTO(@NotNull UUID commandeIdExterne,
        @NotNull @Positive Integer quantite, @NotBlank @Size(max = 128) String cleIdempotence,
        @NotNull LocalDateTime expireLe) {
}

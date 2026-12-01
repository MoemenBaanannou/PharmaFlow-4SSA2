package tn.pharmaflow.supplier_service.dto.reservation;

import java.time.LocalDateTime;
import java.util.UUID;

import tn.pharmaflow.supplier_service.enums.StatutReservation;

public record ReservationOffreResponseDTO(UUID id, UUID offreId,
        UUID commandeIdExterne, Integer quantite, StatutReservation statut,
        String cleIdempotence, LocalDateTime expireLe) {
}

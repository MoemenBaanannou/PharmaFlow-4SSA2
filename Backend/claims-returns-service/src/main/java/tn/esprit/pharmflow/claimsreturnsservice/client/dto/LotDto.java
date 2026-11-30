package tn.esprit.pharmflow.claimsreturnsservice.client.dto;

import java.time.LocalDate;
import java.util.UUID;

/** Lot as returned by inventory-service GET /api/inventory/lots/{lotNumber} (Lot class diagram). */
public record LotDto(UUID id, String numeroLot, LocalDate dateExpiration, Integer quantitePhysique, String statut) {
}

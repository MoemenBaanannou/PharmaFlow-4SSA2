package tn.esprit.pharmflow.claimsreturnsservice.client.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record LigneCommandeDto(UUID id, UUID medicamentIdExterne, String designationSnapshot,
                               Integer quantiteCommandee, BigDecimal prixUnitaireConvenu) {
}

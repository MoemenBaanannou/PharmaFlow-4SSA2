package tn.pharmaflow.supplier_service.dto.offre;

import java.math.BigDecimal;
import java.util.UUID;

public record OffreProduitResponseDTO(UUID id, Long medicamentIdExterne,
        UUID fournisseurUserId, BigDecimal prixUnitaire, String devise,
        Integer quantiteDisponible, Boolean active) {
}

package tn.pharmaflow.supplier_service.dto;

import java.math.BigDecimal;

public record OffreProduitResponse(
        Long offreId,
        Long medicamentId,
        Long fournisseurUserId,
        Integer quantiteDisponible,
        BigDecimal prixUnitaire,
        boolean active) {
}

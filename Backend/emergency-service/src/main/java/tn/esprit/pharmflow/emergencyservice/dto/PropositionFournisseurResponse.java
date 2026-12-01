package tn.esprit.pharmflow.emergencyservice.dto;

import java.math.BigDecimal;

import tn.esprit.pharmflow.emergencyservice.entity.StatutPropositionFournisseur;

public record PropositionFournisseurResponse(
        Long id,
        Long demandeUrgenteId,
        Long fournisseurUserId,
        Integer quantiteProposee,
        BigDecimal prixUnitaire,
        StatutPropositionFournisseur statut) {
}

package tn.esprit.pharmflow.claimsreturnsservice.client.dto;

import java.util.UUID;

/** Answer of supplier-service GET /api/suppliers/{id}/verification (Fournisseur.statut in the diagram). */
public record FournisseurVerificationDto(UUID id, String nom, String statut) {

    public boolean estActif() {
        return "ACTIF".equalsIgnoreCase(statut);
    }
}

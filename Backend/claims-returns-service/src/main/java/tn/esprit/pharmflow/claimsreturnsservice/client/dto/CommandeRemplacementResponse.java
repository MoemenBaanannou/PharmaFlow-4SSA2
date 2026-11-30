package tn.esprit.pharmflow.claimsreturnsservice.client.dto;

import java.util.UUID;

public record CommandeRemplacementResponse(UUID commandeId, String statut) {
}

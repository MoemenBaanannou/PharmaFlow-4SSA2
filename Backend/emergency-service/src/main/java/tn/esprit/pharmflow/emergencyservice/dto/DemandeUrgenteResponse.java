package tn.esprit.pharmflow.emergencyservice.dto;

import java.time.Instant;

import tn.esprit.pharmflow.emergencyservice.entity.StatutDemandeUrgente;

public record DemandeUrgenteResponse(
        Long id,
        Long medicamentId,
        Long pharmacienUserId,
        Integer quantite,
        StatutDemandeUrgente statut,
        Instant dateCreation,
        Long commandeId,
        Long propositionRetenueId) {
}

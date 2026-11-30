package tn.esprit.pharmflow.claimsreturnsservice.client.dto;

import java.util.List;
import java.util.UUID;

/** reclamationId is the idempotency key: Order must return the existing order if called twice. */
public record CommandeRemplacementRequest(UUID reclamationId, UUID pharmacieId, UUID fournisseurId,
                                          List<LigneRemplacement> lignes) {

    public record LigneRemplacement(UUID medicamentId, Integer quantite) {
    }
}

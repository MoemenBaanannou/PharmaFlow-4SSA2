package tn.esprit.pharmflow.claimsreturnsservice.client.dto;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Order as returned by order-service GET /api/orders/{id} (field names from the Commande class diagram). */
public record CommandeDto(UUID id, UUID pharmacieIdExterne, UUID fournisseurIdExterne, String statut,
                          LocalDateTime dateCreation, List<LigneCommandeDto> lignes) {

    public Optional<LigneCommandeDto> ligne(UUID ligneCommandeId) {
        return lignes == null ? Optional.empty()
                : lignes.stream().filter(l -> l.id().equals(ligneCommandeId)).findFirst();
    }
}

package tn.esprit.pharmflow.claimsreturnsservice.client.dto;

import java.time.LocalDateTime;
import java.util.UUID;

/** Delivery as returned by delivery-service GET /api/deliveries/order/{orderId} (Livraison uses String ids). */
public record LivraisonDto(String id, UUID commandeIdExterne, String statut, LocalDateTime dateReception) {

    public boolean estLivree() {
        return "LIVREE".equalsIgnoreCase(statut) && dateReception != null;
    }
}

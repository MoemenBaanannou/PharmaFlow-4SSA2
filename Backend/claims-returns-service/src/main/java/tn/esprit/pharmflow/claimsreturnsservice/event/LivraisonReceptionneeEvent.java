package tn.esprit.pharmflow.claimsreturnsservice.event;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;

/** Consumed from the Delivery service (routing key delivery.livraison.receptionnee). Proposal, see CONTRACTS.md. */
public record LivraisonReceptionneeEvent(UUID eventId, Instant occurredAt, String livraisonId, UUID commandeId,
                                         LocalDateTime dateReception) {
}

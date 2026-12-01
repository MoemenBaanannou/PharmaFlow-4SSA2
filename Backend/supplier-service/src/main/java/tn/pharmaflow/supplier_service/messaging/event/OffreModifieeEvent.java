package tn.pharmaflow.supplier_service.messaging.event;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record OffreModifieeEvent(UUID eventId, UUID offreId, UUID fournisseurUserId,
        List<String> champsModifies, Instant dateEvenement, int schemaVersion) {
}

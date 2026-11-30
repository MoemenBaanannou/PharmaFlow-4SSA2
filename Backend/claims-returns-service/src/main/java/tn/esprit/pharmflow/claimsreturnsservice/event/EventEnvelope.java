package tn.esprit.pharmflow.claimsreturnsservice.event;

import java.time.Instant;
import java.util.UUID;

/**
 * What goes on the wire. Matches the EvenementTraite class of the Notification diagram:
 * consumers store eventId to ignore duplicates (idempotency) and check schemaVersion.
 */
public record EventEnvelope<T extends ClaimsEvent>(UUID eventId, String eventType, String producteur,
                                                   int schemaVersion, Instant occurredAt, T payload) {

    public static final String PRODUCTEUR = "claims-returns-service";
    public static final int SCHEMA_VERSION = 1;

    public static <T extends ClaimsEvent> EventEnvelope<T> of(T payload) {
        return new EventEnvelope<>(UUID.randomUUID(), payload.eventType(), PRODUCTEUR, SCHEMA_VERSION,
                Instant.now(), payload);
    }
}

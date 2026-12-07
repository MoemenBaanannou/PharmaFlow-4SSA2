package tn.pharmaflow.supplier_service.messaging.outbox;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

// Constat de l'essai sur vrai broker : avec un delai fixe de 2 s et 5 tentatives, un arret de
// RabbitMQ d'environ 20 s suffisait a passer un evenement en BLOQUE (reprise manuelle requise).
class OutboxBackoffTests {
    private static final Instant T0 = Instant.parse("2026-12-07T21:00:00Z");

    @Test void leDelaiDoubleAChaqueEchecPuisResteAuPlafond() {
        long[] attendus = {2_000, 4_000, 8_000, 16_000, 32_000, 64_000, 128_000, 256_000, 300_000, 300_000};
        for (int tentative = 1; tentative <= attendus.length; tentative++) {
            assertEquals(attendus[tentative - 1], OutboxMessage.delaiApresEchec(tentative, 2_000, 300_000),
                    "tentative " + tentative);
        }
    }

    @Test void aucunDepassementPourUnGrandNombreDeTentatives() {
        assertEquals(300_000, OutboxMessage.delaiApresEchec(Integer.MAX_VALUE, 2_000, 300_000));
        assertEquals(Long.MAX_VALUE, OutboxMessage.delaiApresEchec(200, Long.MAX_VALUE, Long.MAX_VALUE));
    }

    @Test void unPlafondInferieurAuDelaiDeBaseGardeLeDelaiDeBase() {
        assertEquals(2_000, OutboxMessage.delaiApresEchec(1, 2_000, 500));
        assertEquals(2_000, OutboxMessage.delaiApresEchec(5, 2_000, 500));
    }

    @Test void avecLesValeursParDefautUnePanneDeDixMinutesNeBloquePasLEvenement() {
        var message = new OutboxMessage(UUID.randomUUID(), UUID.randomUUID(), "{\"schemaVersion\":1}", T0);
        Instant maintenant = T0;
        while (Duration.between(T0, maintenant).compareTo(Duration.ofMinutes(10)) < 0) {
            message.commencerTentative();
            message.echouer(maintenant, 10, 2_000, 300_000);
            assertEquals(OutboxMessage.Etat.EN_ATTENTE, message.getEtat(), "bloque apres " + Duration.between(T0, maintenant));
            maintenant = message.getProchaineTentative();
        }
    }

    @Test void leMaximumDeTentativesBloqueToujoursSansPerdreLeMessage() {
        var message = new OutboxMessage(UUID.randomUUID(), UUID.randomUUID(), "{\"schemaVersion\":1}", T0);
        for (int k = 0; k < 3; k++) { message.commencerTentative(); message.echouer(T0, 3, 1_000, 60_000); }
        assertEquals(OutboxMessage.Etat.BLOQUE, message.getEtat());
        assertEquals(3, message.getTentatives());
        assertEquals("{\"schemaVersion\":1}", message.getPayload());
    }
}

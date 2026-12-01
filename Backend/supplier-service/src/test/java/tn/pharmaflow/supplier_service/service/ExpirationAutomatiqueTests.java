package tn.pharmaflow.supplier_service.service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import tn.pharmaflow.supplier_service.enums.StatutReservation;
import tn.pharmaflow.supplier_service.scheduling.ExpirationReservationsScheduler;

import static org.junit.jupiter.api.Assertions.*;

@Import(HorlogeTestConfig.class)
class ExpirationAutomatiqueTests extends SupportIntegrationService {
    @Autowired private ReservationOffreService reservations;
    @Autowired private HorlogeTestConfig.HorlogeMutable horloge;

    @BeforeEach
    void fixerLeTemps() {
        horloge.reinitialiser();
    }

    @Test
    void unPassageExpireSeulementLesActivesEchuesEtNeRestitueJamaisDeuxFois() {
        var offre = nouvelleOffre(100);
        LocalDateTime maintenant = LocalDateTime.now(horloge);
        var echue = reservations.creerReservation(offre.getId(), UUID.randomUUID(), 20,
                UUID.randomUUID().toString(), maintenant.plusMinutes(5));
        var future = reservations.creerReservation(offre.getId(), UUID.randomUUID(), 30,
                UUID.randomUUID().toString(), maintenant.plusMinutes(20));
        var confirmee = reservations.creerReservation(offre.getId(), UUID.randomUUID(), 10,
                UUID.randomUUID().toString(), maintenant.plusMinutes(5));
        reservations.confirmerReservation(confirmee.getId());
        horloge.avancer(Duration.ofMinutes(5));
        var scheduler = new ExpirationReservationsScheduler(reservations);
        scheduler.expirer();
        scheduler.expirer();
        assertEquals(60, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
        assertEquals(StatutReservation.EXPIREE, reservations.consulterReservation(echue.getId()).getStatut());
        assertEquals(StatutReservation.ACTIVE, reservations.consulterReservation(future.getId()).getStatut());
        assertEquals(StatutReservation.CONFIRMEE, reservations.consulterReservation(confirmee.getId()).getStatut());
    }
}

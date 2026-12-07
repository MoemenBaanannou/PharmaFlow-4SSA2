package tn.pharmaflow.supplier_service.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import tn.pharmaflow.supplier_service.enums.StatutReservation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class EntitesJpaTests {

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private Validator validator;

    @Test
    void accepteUneOffreAvecZeroUniteEtInitialiseSesChampsTechniques() {
        OffreProduit offre = nouvelleOffre(0);
        entityManager.persist(offre);
        entityManager.flush();

        assertNotNull(offre.getId());
        assertNotNull(offre.getVersion());
        assertEquals(Boolean.TRUE, offre.getActive());
        assertEquals(0, offre.getQuantiteDisponible());
    }

    @Test
    void relieDeuxReservationsALaMemeOffreApresRechargement() {
        OffreProduit offre = nouvelleOffre(100);
        ReservationOffre premiere = nouvelleReservation(offre, 20, UUID.randomUUID().toString());
        ReservationOffre seconde = nouvelleReservation(offre, 30, UUID.randomUUID().toString());
        entityManager.persist(offre);
        entityManager.persist(premiere);
        entityManager.persist(seconde);
        entityManager.flush();
        entityManager.clear();

        OffreProduit rechargee = entityManager.find(OffreProduit.class, offre.getId());
        assertEquals(2, rechargee.getReservations().size());
        assertEquals(50, rechargee.getReservations().stream()
                .mapToInt(ReservationOffre::getQuantite).sum());
        for (ReservationOffre reservation : rechargee.getReservations()) {
            assertEquals(rechargee.getId(), reservation.getOffre().getId());
            assertEquals(StatutReservation.ACTIVE, reservation.getStatut());
        }
        // Le debit du stock appartient au futur service transactionnel.
        assertEquals(100, rechargee.getQuantiteDisponible());
    }

    @Test
    void incrementeLaVersionLorsDuneModification() {
        OffreProduit offre = nouvelleOffre(100);
        entityManager.persist(offre);
        entityManager.flush();
        Long ancienneVersion = offre.getVersion();

        offre.setQuantiteDisponible(80);
        entityManager.flush();

        assertTrue(offre.getVersion() > ancienneVersion);
    }

    @Test
    void refusePrixNulEtStockNegatif() {
        OffreProduit offre = new OffreProduit(tn.pharmaflow.supplier_service.testconfig.IdsTest.medicament(), UUID.randomUUID(),
                BigDecimal.ZERO, "EUR", -1);

        Set<String> champsInvalides = validator.validate(offre).stream()
                .map(violation -> violation.getPropertyPath().toString())
                .collect(Collectors.toSet());

        assertEquals(Set.of("prixUnitaire", "quantiteDisponible"), champsInvalides);
    }

    @Test
    void imposeUneCleIdempotenceUniqueDansMySql() {
        OffreProduit offre = nouvelleOffre(100);
        String cle = UUID.randomUUID().toString();
        entityManager.persist(offre);
        entityManager.persist(nouvelleReservation(offre, 20, cle));
        entityManager.flush();

        entityManager.persist(nouvelleReservation(offre, 30, cle));
        assertThrows(PersistenceException.class, entityManager::flush);
    }

    @Test
    void interditDeLibererUneReservationConfirmee() {
        ReservationOffre reservation = nouvelleReservation(nouvelleOffre(100), 20, "confirmation");
        reservation.changerStatut(StatutReservation.CONFIRMEE);

        assertThrows(IllegalStateException.class,
                () -> reservation.changerStatut(StatutReservation.LIBEREE));
        assertEquals(StatutReservation.CONFIRMEE, reservation.getStatut());
    }

    private OffreProduit nouvelleOffre(int quantite) {
        return new OffreProduit(tn.pharmaflow.supplier_service.testconfig.IdsTest.medicament(), UUID.randomUUID(),
                new BigDecimal("12.5000"), "EUR", quantite);
    }

    private ReservationOffre nouvelleReservation(OffreProduit offre, int quantite, String cle) {
        return new ReservationOffre(offre, UUID.randomUUID(), quantite, cle,
                LocalDateTime.now().plusMinutes(15));
    }
}

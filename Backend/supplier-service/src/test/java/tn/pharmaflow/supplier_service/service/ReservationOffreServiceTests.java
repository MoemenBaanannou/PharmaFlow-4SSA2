package tn.pharmaflow.supplier_service.service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.support.TransactionTemplate;
import tn.pharmaflow.supplier_service.entity.OffreProduit;
import tn.pharmaflow.supplier_service.entity.ReservationOffre;
import tn.pharmaflow.supplier_service.enums.StatutReservation;
import tn.pharmaflow.supplier_service.exception.BusinessException;
import tn.pharmaflow.supplier_service.exception.ConflitConcurrenceException;
import tn.pharmaflow.supplier_service.exception.ResourceNotFoundException;

import static org.junit.jupiter.api.Assertions.*;

@Import(HorlogeTestConfig.class)
class ReservationOffreServiceTests extends SupportIntegrationService {
    @Autowired
    private ReservationOffreService reservations;
    @Autowired
    private HorlogeTestConfig.HorlogeMutable horloge;

    @BeforeEach
    void fixerHeureMetier() {
        horloge.reinitialiser();
    }

    private LocalDateTime expiration() {
        return LocalDateTime.now(horloge).plusMinutes(15);
    }

    private ReservationOffre reserver(OffreProduit offre, int quantite) {
        return reservations.creerReservation(offre.getId(), UUID.randomUUID(), quantite,
                UUID.randomUUID().toString(), expiration());
    }

    @Test
    void reserveDeuxPharmaciesEtConserveLeStock() {
        OffreProduit offre = nouvelleOffre(100);
        ReservationOffre premiere = reserver(offre, 20);
        ReservationOffre seconde = reserver(offre, 30);
        assertEquals(50, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
        assertEquals(2, reservations.rechercherParOffre(offre.getId()).size());
        assertEquals(premiere.getId(), reservations.consulterReservation(premiere.getId()).getId());
        assertEquals(seconde.getId(), reservations.rechercherParCommande(seconde.getCommandeIdExterne()).get(0).getId());
        assertTrue(reservations.listerReservations().stream().anyMatch(r -> r.getId().equals(premiere.getId())));
    }

    @Test
    void peutReserverExactementToutLeStock() {
        OffreProduit offre = nouvelleOffre(20);
        reserver(offre, 20);
        assertEquals(0, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    void refuseUneOffreInexistanteEtUneReservationInexistante() {
        assertThrows(ResourceNotFoundException.class, () -> reservations.creerReservation(
                UUID.randomUUID(), UUID.randomUUID(), 1, "offre-absente", expiration()));
        assertThrows(ResourceNotFoundException.class, () -> reservations.consulterReservation(UUID.randomUUID()));
        assertThrows(ResourceNotFoundException.class, () -> reservations.rechercherParOffre(UUID.randomUUID()));
    }

    @Test
    void refuseUneOffreInactive() {
        OffreProduit offre = nouvelleOffre(100);
        offres.desactiverOffre(offre.getId(), fournisseur, offre.getVersion());
        BusinessException erreur = assertThrows(BusinessException.class, () -> reserver(offre, 20));
        assertEquals("OFFRE_INACTIVE", erreur.getCode());
        assertEquals(100, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
        assertTrue(reservations.rechercherParOffre(offre.getId()).isEmpty());
    }

    @Test
    void refuseUnStockInsuffisantSansDebit() {
        OffreProduit offre = nouvelleOffre(10);
        BusinessException erreur = assertThrows(BusinessException.class, () -> reserver(offre, 20));
        assertEquals("STOCK_INSUFFISANT", erreur.getCode());
        assertEquals(10, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
        assertTrue(reservations.rechercherParOffre(offre.getId()).isEmpty());
    }

    @Test
    void refuseQuantitesNullesNegativesEtClesInvalides() {
        OffreProduit offre = nouvelleOffre(100);
        assertThrows(BusinessException.class, () -> reserver(offre, 0));
        assertThrows(BusinessException.class, () -> reserver(offre, -1));
        assertThrows(BusinessException.class, () -> reservations.creerReservation(offre.getId(),
                UUID.randomUUID(), null, "quantite-null", expiration()));
        for (String cle : new String[] {null, "", "   ", "x".repeat(129)}) {
            assertThrows(BusinessException.class, () -> reservations.creerReservation(offre.getId(),
                    UUID.randomUUID(), 1, cle, expiration()));
        }
        assertEquals(100, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    void refuseUneNouvelleReservationDejaExpiree() {
        OffreProduit offre = nouvelleOffre(100);
        assertThrows(BusinessException.class, () -> reservations.creerReservation(offre.getId(),
                UUID.randomUUID(), 1, "expiration-passee", LocalDateTime.now(horloge)));
        assertEquals(100, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    void repeteLaMemeCleSansSecondDebitMemeApresLiberation() {
        OffreProduit offre = nouvelleOffre(100);
        UUID commande = UUID.randomUUID();
        String cle = UUID.randomUUID().toString();
        LocalDateTime date = expiration().withNano(123456789);
        ReservationOffre premiere = reservations.creerReservation(offre.getId(), commande, 20, cle, date);
        ReservationOffre repetition = reservations.creerReservation(offre.getId(), commande, 20, cle, date);
        assertEquals(premiere.getId(), repetition.getId());
        assertEquals(80, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
        reservations.libererReservation(premiere.getId());
        horloge.avancer(Duration.ofHours(1));
        ReservationOffre ancienne = reservations.creerReservation(offre.getId(), commande, 20, cle, date);
        assertEquals(StatutReservation.LIBEREE, ancienne.getStatut());
        assertEquals(1, reservations.rechercherParOffre(offre.getId()).size());
        assertEquals(100, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    void refuseLaReutilisationDeClePourUnAutreContenu() {
        OffreProduit offre = nouvelleOffre(100);
        ReservationOffre premiere = reserver(offre, 20);
        BusinessException erreur = assertThrows(BusinessException.class, () -> reservations.creerReservation(
                offre.getId(), premiere.getCommandeIdExterne(), 30, premiere.getCleIdempotence(), premiere.getExpireLe()));
        assertEquals("CLE_IDEMPOTENCE_REUTILISEE", erreur.getCode());
        assertEquals(80, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    void libereUneSeuleFoisSansSupprimerHistorique() {
        OffreProduit offre = nouvelleOffre(100);
        ReservationOffre reservation = reserver(offre, 20);
        reservations.libererReservation(reservation.getId());
        reservations.libererReservation(reservation.getId());
        assertEquals(100, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
        assertEquals(StatutReservation.LIBEREE, reservations.consulterReservation(reservation.getId()).getStatut());
        assertTrue(reservationRepository.existsById(reservation.getId()));
    }

    @Test
    void confirmeSansSecondDebitEtRefuseLiberationConfirmee() {
        OffreProduit offre = nouvelleOffre(100);
        ReservationOffre reservation = reserver(offre, 20);
        reservations.confirmerReservation(reservation.getId());
        reservations.confirmerReservation(reservation.getId());
        assertThrows(BusinessException.class, () -> reservations.libererReservation(reservation.getId()));
        horloge.avancer(Duration.ofHours(1));
        assertEquals(0, reservations.traiterReservationsExpirees());
        assertEquals(80, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
        assertEquals(StatutReservation.CONFIRMEE, reservations.consulterReservation(reservation.getId()).getStatut());
    }

    @Test
    void expireALaBorneExacteEtRestitueUneSeuleFois() {
        OffreProduit offre = nouvelleOffre(100);
        ReservationOffre reservation = reserver(offre, 20);
        horloge.avancer(Duration.ofMinutes(15));
        assertThrows(BusinessException.class, () -> reservations.confirmerReservation(reservation.getId()));
        assertEquals(1, reservations.traiterReservationsExpirees());
        assertEquals(0, reservations.traiterReservationsExpirees());
        reservations.libererReservation(reservation.getId());
        assertEquals(100, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
        assertEquals(StatutReservation.EXPIREE, reservations.consulterReservation(reservation.getId()).getStatut());
    }

    @Test
    void uneLiberationTardiveDevientUneExpiration() {
        OffreProduit offre = nouvelleOffre(100);
        ReservationOffre reservation = reserver(offre, 20);
        horloge.avancer(Duration.ofHours(1));
        assertEquals(StatutReservation.EXPIREE, reservations.libererReservation(reservation.getId()).getStatut());
        assertThrows(BusinessException.class, () -> reservations.confirmerReservation(reservation.getId()));
        assertEquals(100, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    void unLotExpireAdditionneCorrectementLesRestitutions() {
        OffreProduit offre = nouvelleOffre(100);
        reserver(offre, 20);
        reserver(offre, 30);
        horloge.avancer(Duration.ofMinutes(15));
        assertEquals(2, reservations.traiterReservationsExpirees());
        assertEquals(100, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    void uneAncienneVersionNePeutPasEcraserLeStockReserve() {
        OffreProduit offre = nouvelleOffre(100);
        reserver(offre, 20);
        assertThrows(ConflitConcurrenceException.class, () -> offres.modifierQuantiteDisponible(
                offre.getId(), fournisseur, offre.getVersion(), 100));
        assertEquals(80, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    void refuseUnDebordementEntierSansLiberer() {
        OffreProduit offre = nouvelleOffre(100);
        ReservationOffre reservation = reserver(offre, 20);
        OffreProduit relue = offres.consulterOffre(offre.getId());
        offres.modifierQuantiteDisponible(offre.getId(), fournisseur, relue.getVersion(), Integer.MAX_VALUE);
        BusinessException erreur = assertThrows(BusinessException.class, () -> reservations.libererReservation(reservation.getId()));
        assertEquals("STOCK_TROP_ELEVE", erreur.getCode());
        assertEquals(Integer.MAX_VALUE, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
        assertEquals(StatutReservation.ACTIVE, reservations.consulterReservation(reservation.getId()).getStatut());
    }

    @Test
    @Timeout(45)
    void deuxReservationsConcurrentesNeSurReserventPas() throws Exception {
        OffreProduit offre = nouvelleOffre(100);
        List<Boolean> resultats = executerEnConcurrence(List.of(offre.getId()), null,
                () -> reserver(offre, 80), () -> reserver(offre, 80));
        assertEquals(1, resultats.stream().filter(Boolean::booleanValue).count());
        assertEquals(20, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
        assertEquals(1, reservations.rechercherParOffre(offre.getId()).size());
    }

    @Test
    @Timeout(45)
    void deuxLiberationsConcurrentesNeDoublentPasLeStock() throws Exception {
        OffreProduit offre = nouvelleOffre(100);
        ReservationOffre reservation = reserver(offre, 20);
        List<Boolean> resultats = executerEnConcurrence(List.of(offre.getId()), reservation.getId(),
                () -> reservations.libererReservation(reservation.getId()),
                () -> reservations.libererReservation(reservation.getId()));
        assertEquals(1, resultats.stream().filter(Boolean::booleanValue).count());
        reservations.libererReservation(reservation.getId());
        assertEquals(100, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    @Timeout(45)
    void confirmationEtLiberationConcurrentesRestentCoherentes() throws Exception {
        OffreProduit offre = nouvelleOffre(100);
        ReservationOffre reservation = reserver(offre, 20);
        List<Boolean> resultats = executerEnConcurrence(List.of(offre.getId()), reservation.getId(),
                () -> reservations.confirmerReservation(reservation.getId()),
                () -> reservations.libererReservation(reservation.getId()));
        assertEquals(1, resultats.stream().filter(Boolean::booleanValue).count());
        StatutReservation statut = reservations.consulterReservation(reservation.getId()).getStatut();
        assertTrue(statut == StatutReservation.CONFIRMEE || statut == StatutReservation.LIBEREE);
        assertEquals(statut == StatutReservation.CONFIRMEE ? 80 : 100,
                offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    @Timeout(45)
    void uneCleConcurrenteSurDeuxOffresAnnuleLeDebitPerdant() throws Exception {
        OffreProduit premiere = nouvelleOffre(100);
        OffreProduit seconde = nouvelleOffre(100);
        String cle = UUID.randomUUID().toString();
        UUID commande = UUID.randomUUID();
        LocalDateTime date = expiration();
        List<Boolean> resultats = executerEnConcurrence(List.of(premiere.getId(), seconde.getId()), null,
                () -> reservations.creerReservation(premiere.getId(), commande, 20, cle, date),
                () -> reservations.creerReservation(seconde.getId(), commande, 20, cle, date));
        assertEquals(1, resultats.stream().filter(Boolean::booleanValue).count());
        assertEquals(180, offres.consulterOffre(premiere.getId()).getQuantiteDisponible()
                + offres.consulterOffre(seconde.getId()).getQuantiteDisponible());
        assertEquals(1, reservations.rechercherParCommande(commande).size());
    }

    @Test
    @Timeout(45)
    void uneCleConcurrenteIdentiqueSeRelitSansNouveauDebit() throws Exception {
        OffreProduit offre = nouvelleOffre(100);
        UUID commande = UUID.randomUUID();
        String cle = UUID.randomUUID().toString();
        LocalDateTime date = expiration();
        Runnable appel = () -> reservations.creerReservation(offre.getId(), commande, 20, cle, date);
        executerEnConcurrence(List.of(offre.getId()), null, appel, appel);
        ReservationOffre repetition = reservations.creerReservation(offre.getId(), commande, 20, cle, date);
        assertEquals(1, reservations.rechercherParOffre(offre.getId()).size());
        assertEquals(repetition.getId(), reservations.rechercherParCommande(commande).get(0).getId());
        assertEquals(80, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    private List<Boolean> executerEnConcurrence(List<UUID> offreIds, UUID reservationId,
            Runnable gauche, Runnable droite) throws Exception {
        var executants = Executors.newFixedThreadPool(2);
        CyclicBarrier lecturesTerminees = new CyclicBarrier(2);
        try {
            var premier = executants.submit(appelConcurrent(offreIds, reservationId, lecturesTerminees, gauche));
            var second = executants.submit(appelConcurrent(offreIds, reservationId, lecturesTerminees, droite));
            return List.of(premier.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS));
        } finally {
            executants.shutdownNow();
            assertTrue(executants.awaitTermination(5, TimeUnit.SECONDS));
        }
    }

    private Callable<Boolean> appelConcurrent(List<UUID> offreIds, UUID reservationId,
            CyclicBarrier barriere, Runnable action) {
        return () -> {
            try {
                new TransactionTemplate(transactionManager).executeWithoutResult(statut -> {
                    offreIds.forEach(id -> offreRepository.findById(id).orElseThrow());
                    if (reservationId != null) {
                        reservationRepository.findById(reservationId).orElseThrow();
                    }
                    try {
                        barriere.await(10, TimeUnit.SECONDS);
                    } catch (InterruptedException exception) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException(exception);
                    } catch (Exception exception) {
                        throw new IllegalStateException(exception);
                    }
                    action.run();
                });
                return true;
            } catch (ConflitConcurrenceException exception) {
                return false;
            }
        };
    }
}

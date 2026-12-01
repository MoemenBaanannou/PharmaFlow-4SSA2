package tn.pharmaflow.supplier_service.service;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import jakarta.persistence.EntityManager;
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
class ReservationCrudTests extends SupportIntegrationService {
    @Autowired private ReservationOffreService reservations;
    @Autowired private HorlogeTestConfig.HorlogeMutable horloge;
    @Autowired private EntityManager entites;

    @BeforeEach
    void fixerLeTemps() {
        horloge.reinitialiser();
    }

    private ReservationOffre reserver(OffreProduit offre, int quantite) {
        return reservations.creerReservation(offre.getId(), UUID.randomUUID(), quantite,
                UUID.randomUUID().toString(), LocalDateTime.now(horloge).plusMinutes(5));
    }

    private BusinessException refus(String code, Runnable action) {
        BusinessException erreur = assertThrows(BusinessException.class, action::run);
        assertEquals(code, erreur.getCode());
        return erreur;
    }

    @Test
    void modifieLaQuantiteParDifferenceEtPreserveLidempotenceInitiale() {
        var offre = nouvelleOffre(100);
        var initiale = reserver(offre, 20);
        var augmentee = reservations.modifierReservation(initiale.getId(), initiale.getVersion(), 30);
        assertEquals(70, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
        var reduite = reservations.modifierReservation(initiale.getId(), augmentee.getVersion(), 10);
        assertEquals(90, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
        var rejeu = reservations.creerReservation(offre.getId(), initiale.getCommandeIdExterne(), 20,
                initiale.getCleIdempotence(), initiale.getExpireLe());
        assertEquals(initiale.getId(), rejeu.getId());
        assertEquals(10, rejeu.getQuantite());
        assertEquals(20, rejeu.getQuantiteInitiale());
        refus("CLE_IDEMPOTENCE_REUTILISEE", () -> reservations.creerReservation(offre.getId(),
                initiale.getCommandeIdExterne(), 10, initiale.getCleIdempotence(), initiale.getExpireLe()));
        assertEquals(reduite.getVersion(), reservations.consulterReservation(initiale.getId()).getVersion());
        assertEquals(90, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    void refuseQuantiteInvalideEtStockInsuffisantSansModificationPartielle() {
        var offre = nouvelleOffre(100);
        var reservation = reserver(offre, 20);
        for (Integer quantite : new Integer[]{null, 0, -1}) {
            refus("DONNEES_INVALIDES", () -> reservations.modifierReservation(
                    reservation.getId(), reservation.getVersion(), quantite));
        }
        refus("STOCK_INSUFFISANT", () -> reservations.modifierReservation(
                reservation.getId(), reservation.getVersion(), 101));
        assertEquals(20, reservations.consulterReservation(reservation.getId()).getQuantite());
        assertEquals(80, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    void uneOffreInactivePermetDeReduireMaisPasDaugmenterLaReservation() {
        var offre = nouvelleOffre(100);
        var reservation = reserver(offre, 20);
        offres.desactiverOffre(offre.getId(), fournisseur, offres.consulterOffre(offre.getId()).getVersion());
        refus("OFFRE_INACTIVE", () -> reservations.modifierReservation(
                reservation.getId(), reservation.getVersion(), 30));
        reservations.modifierReservation(reservation.getId(), reservation.getVersion(), 10);
        assertEquals(90, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    void refuseUneModificationTermineeOuEchue() {
        var offre = nouvelleOffre(100);
        var liberee = reserver(offre, 20);
        var terminale = reservations.libererReservation(liberee.getId());
        refus("STATUT_INCOMPATIBLE", () -> reservations.modifierReservation(terminale.getId(), terminale.getVersion(), 10));
        var echue = reserver(offre, 20);
        horloge.avancer(Duration.ofMinutes(5));
        refus("RESERVATION_EXPIREE", () -> reservations.modifierReservation(echue.getId(), echue.getVersion(), 10));
        assertEquals(80, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    void supprimeLogiquementUneActiveSansPerdreHistoriqueNiCle() {
        var offre = nouvelleOffre(100);
        var reservation = reserver(offre, 20);
        reservations.supprimerReservation(reservation.getId(), reservation.getVersion());
        var historique = reservationRepository.findById(reservation.getId()).orElseThrow();
        assertNotNull(historique.getSupprimeLe());
        assertEquals(StatutReservation.LIBEREE, historique.getStatut());
        assertEquals(100, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
        assertThrows(ResourceNotFoundException.class, () -> reservations.consulterReservation(reservation.getId()));
        assertThrows(ResourceNotFoundException.class, () -> reservations.supprimerReservation(reservation.getId(), reservation.getVersion()));
        assertTrue(reservations.rechercherParOffre(offre.getId()).isEmpty());
        assertTrue(reservations.rechercherParCommande(reservation.getCommandeIdExterne()).isEmpty());
        assertTrue(reservations.listerReservations().stream().noneMatch(r -> r.getId().equals(reservation.getId())));
        refus("RESERVATION_SUPPRIMEE", () -> reservations.creerReservation(offre.getId(), reservation.getCommandeIdExterne(),
                20, reservation.getCleIdempotence(), reservation.getExpireLe()));
        refus("HISTORIQUE_RESERVATIONS", () -> offres.supprimerOffre(offre.getId(), fournisseur,
                offres.consulterOffre(offre.getId()).getVersion()));
        assertTrue(reservationRepository.existsByCleIdempotence(reservation.getCleIdempotence()));
        assertEquals(100, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    void archiverUneLibereeEtUneExpireeNeRestitueRienUneDeuxiemeFois() {
        var offre = nouvelleOffre(100);
        var premiere = reserver(offre, 20);
        var liberee = reservations.libererReservation(premiere.getId());
        reservations.supprimerReservation(liberee.getId(), liberee.getVersion());
        var seconde = reserver(offre, 30);
        horloge.avancer(Duration.ofMinutes(5));
        assertEquals(1, reservations.traiterReservationsExpirees());
        var expiree = reservations.consulterReservation(seconde.getId());
        reservations.supprimerReservation(expiree.getId(), expiree.getVersion());
        assertEquals(0, reservations.traiterReservationsExpirees());
        assertEquals(100, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    void refuseLaSuppressionEtLaModificationDuneConfirmee() {
        var offre = nouvelleOffre(100);
        var initiale = reserver(offre, 20);
        var confirmee = reservations.confirmerReservation(initiale.getId());
        refus("RESERVATION_CONFIRMEE", () -> reservations.supprimerReservation(confirmee.getId(), confirmee.getVersion()));
        refus("STATUT_INCOMPATIBLE", () -> reservations.modifierReservation(confirmee.getId(), confirmee.getVersion(), 10));
        assertNull(reservationRepository.findById(initiale.getId()).orElseThrow().getSupprimeLe());
        assertEquals(80, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    void supprimerUneActiveEchueExpirePuisArchive() {
        var offre = nouvelleOffre(100);
        var reservation = reserver(offre, 20);
        horloge.avancer(Duration.ofMinutes(5));
        reservations.supprimerReservation(reservation.getId(), reservation.getVersion());
        var historique = reservationRepository.findById(reservation.getId()).orElseThrow();
        assertEquals(StatutReservation.EXPIREE, historique.getStatut());
        assertNotNull(historique.getSupprimeLe());
        assertEquals(100, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    void refuseUneAncienneVersionEtUnDebordementSansRestitutionPartielle() {
        var offre = nouvelleOffre(100);
        var reservation = reserver(offre, 20);
        var modifiee = reservations.modifierReservation(reservation.getId(), reservation.getVersion(), 30);
        assertThrows(ConflitConcurrenceException.class,
                () -> reservations.supprimerReservation(reservation.getId(), reservation.getVersion()));
        offres.modifierQuantiteDisponible(offre.getId(), fournisseur,
                offres.consulterOffre(offre.getId()).getVersion(), Integer.MAX_VALUE);
        refus("STOCK_TROP_ELEVE", () -> reservations.modifierReservation(modifiee.getId(), modifiee.getVersion(), 10));
        assertEquals(30, reservations.consulterReservation(reservation.getId()).getQuantite());
        assertEquals(Integer.MAX_VALUE, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    void uneAncienneLigneSansEmpreinteConserveSaDemandeAvantLaPremiereModification() {
        var offre = nouvelleOffre(100);
        var reservation = reserver(offre, 20);
        new TransactionTemplate(transactionManager).executeWithoutResult(statut ->
                entites.createNativeQuery("UPDATE reservation_offre SET quantite_initiale=NULL WHERE id=UUID_TO_BIN(:id)")
                        .setParameter("id", reservation.getId().toString()).executeUpdate());
        reservations.modifierReservation(reservation.getId(), reservation.getVersion(), 30);
        var rejeu = reservations.creerReservation(offre.getId(), reservation.getCommandeIdExterne(), 20,
                reservation.getCleIdempotence(), reservation.getExpireLe());
        assertEquals(reservation.getId(), rejeu.getId());
        assertEquals(20, rejeu.getQuantiteInitiale());
        assertEquals(70, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    @Timeout(45)
    void modificationEtLiberationConcurrentesGardentUnStockCoherent() throws Exception {
        var offre = nouvelleOffre(100);
        var reservation = reserver(offre, 20);
        var resultats = enConcurrence(offre.getId(), reservation.getId(),
                () -> reservations.modifierReservation(reservation.getId(), reservation.getVersion(), 30),
                () -> reservations.libererReservation(reservation.getId()));
        assertEquals(1, resultats.stream().filter(Boolean::booleanValue).count());
        var finale = reservations.consulterReservation(reservation.getId());
        assertEquals(finale.getStatut() == StatutReservation.ACTIVE ? 70 : 100,
                offres.consulterOffre(offre.getId()).getQuantiteDisponible());
        reservations.libererReservation(reservation.getId());
        assertEquals(100, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    @Timeout(45)
    void deuxSuppressionsConcurrentesNeRestituentQuuneFois() throws Exception {
        var offre = nouvelleOffre(100);
        var reservation = reserver(offre, 20);
        Runnable supprimer = () -> reservations.supprimerReservation(reservation.getId(), reservation.getVersion());
        var resultats = enConcurrence(offre.getId(), reservation.getId(), supprimer, supprimer);
        assertEquals(1, resultats.stream().filter(Boolean::booleanValue).count());
        assertNotNull(reservationRepository.findById(reservation.getId()).orElseThrow().getSupprimeLe());
        assertEquals(100, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    @Timeout(45)
    void expirationEtSuppressionConcurrentesNeDoublentPasLaRestitution() throws Exception {
        var offre = nouvelleOffre(100);
        var reservation = reserver(offre, 20);
        horloge.avancer(Duration.ofMinutes(5));
        var resultats = enConcurrence(offre.getId(), reservation.getId(), reservations::traiterReservationsExpirees,
                () -> reservations.supprimerReservation(reservation.getId(), reservation.getVersion()));
        assertEquals(1, resultats.stream().filter(Boolean::booleanValue).count());
        var historique = reservationRepository.findById(reservation.getId()).orElseThrow();
        assertEquals(StatutReservation.EXPIREE, historique.getStatut());
        assertEquals(100, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    private List<Boolean> enConcurrence(UUID offreId, UUID reservationId, Runnable gauche, Runnable droite) throws Exception {
        var executants = Executors.newFixedThreadPool(2);
        var barriere = new CyclicBarrier(2);
        try {
            var premier = executants.submit(appel(offreId, reservationId, barriere, gauche));
            var second = executants.submit(appel(offreId, reservationId, barriere, droite));
            return List.of(premier.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS));
        } finally {
            executants.shutdownNow();
            assertTrue(executants.awaitTermination(5, TimeUnit.SECONDS));
        }
    }

    private Callable<Boolean> appel(UUID offreId, UUID reservationId, CyclicBarrier barriere, Runnable action) {
        return () -> {
            try {
                new TransactionTemplate(transactionManager).executeWithoutResult(statut -> {
                    offreRepository.findById(offreId).orElseThrow();
                    reservationRepository.findById(reservationId).orElseThrow();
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

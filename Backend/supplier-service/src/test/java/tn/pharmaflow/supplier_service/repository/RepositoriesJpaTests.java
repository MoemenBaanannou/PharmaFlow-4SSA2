package tn.pharmaflow.supplier_service.repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import tn.pharmaflow.supplier_service.entity.OffreProduit;
import tn.pharmaflow.supplier_service.testconfig.IdsTest;
import tn.pharmaflow.supplier_service.entity.ReservationOffre;
import tn.pharmaflow.supplier_service.enums.StatutReservation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class RepositoriesJpaTests {

    private static final LocalDateTime DATE_REFERENCE = LocalDateTime.of(2030, 1, 1, 12, 0);

    @Autowired
    private OffreProduitRepository offreRepository;

    @Autowired
    private ReservationOffreRepository reservationRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void sauvegardeEtRetrouveUneOffreParIdentifiant() {
        OffreProduit offre = enregistrerOffre(UUID.randomUUID(), IdsTest.medicament(), true);
        UUID id = offre.getId();
        entityManager.clear();

        OffreProduit retrouvee = offreRepository.findById(id).orElseThrow();

        assertNotNull(id);
        assertEquals(offre.getFournisseurUserId(), retrouvee.getFournisseurUserId());
        assertEquals(0, new BigDecimal("12.5000").compareTo(retrouvee.getPrixUnitaire()));
        assertTrue(offreRepository.findById(UUID.randomUUID()).isEmpty());
    }

    @Test
    void rechercheParFournisseurEtVerifieAppartenance() {
        UUID fournisseur = UUID.randomUUID();
        OffreProduit active = enregistrerOffre(fournisseur, IdsTest.medicament(), true);
        OffreProduit inactive = enregistrerOffre(fournisseur, IdsTest.medicament(), false);
        OffreProduit autre = enregistrerOffre(UUID.randomUUID(), IdsTest.medicament(), true);

        assertEquals(Set.of(active.getId(), inactive.getId()),
                idsOffres(offreRepository.findByFournisseurUserId(fournisseur)));
        assertEquals(Set.of(active.getId()),
                idsOffres(offreRepository.findByFournisseurUserIdAndActiveTrue(fournisseur)));
        assertTrue(offreRepository.existsByIdAndFournisseurUserId(active.getId(), fournisseur));
        assertTrue(offreRepository.existsByIdAndFournisseurUserId(inactive.getId(), fournisseur));
        assertFalse(offreRepository.existsByIdAndFournisseurUserId(autre.getId(), fournisseur));
        assertFalse(offreRepository.existsByIdAndFournisseurUserId(UUID.randomUUID(), fournisseur));
    }

    @Test
    void rechercheUniquementLesOffresActives() {
        OffreProduit active = enregistrerOffre(UUID.randomUUID(), IdsTest.medicament(), true);
        OffreProduit inactive = enregistrerOffre(UUID.randomUUID(), IdsTest.medicament(), false);

        List<OffreProduit> resultat = offreRepository.findByActiveTrue();

        assertTrue(idsOffres(resultat).contains(active.getId()));
        assertFalse(idsOffres(resultat).contains(inactive.getId()));
        assertTrue(resultat.stream().allMatch(offre -> Boolean.TRUE.equals(offre.getActive())));
    }

    @Test
    void rechercheParMedicamentIndependammentDeLActivite() {
        Long medicament = IdsTest.medicament();
        OffreProduit active = enregistrerOffre(UUID.randomUUID(), medicament, true);
        OffreProduit inactive = enregistrerOffre(UUID.randomUUID(), medicament, false);
        enregistrerOffre(UUID.randomUUID(), IdsTest.medicament(), true);

        assertEquals(Set.of(active.getId(), inactive.getId()),
                idsOffres(offreRepository.findByMedicamentIdExterne(medicament)));
        assertTrue(offreRepository.findByMedicamentIdExterne(IdsTest.medicament()).isEmpty());
    }

    @Test
    void sauvegardeReservationEtRechercheParOffreEtCommande() {
        OffreProduit premiereOffre = enregistrerOffre(UUID.randomUUID(), IdsTest.medicament(), true);
        OffreProduit autreOffre = enregistrerOffre(UUID.randomUUID(), IdsTest.medicament(), true);
        UUID commande = UUID.randomUUID();
        ReservationOffre premiere = enregistrerReservation(premiereOffre, commande,
                DATE_REFERENCE, StatutReservation.ACTIVE);
        ReservationOffre seconde = enregistrerReservation(autreOffre, commande,
                DATE_REFERENCE, StatutReservation.ACTIVE);
        ReservationOffre autreCommande = enregistrerReservation(premiereOffre, UUID.randomUUID(),
                DATE_REFERENCE, StatutReservation.ACTIVE);
        entityManager.clear();

        ReservationOffre retrouvee = reservationRepository.findById(premiere.getId()).orElseThrow();

        assertEquals(premiereOffre.getId(), retrouvee.getOffre().getId());
        assertEquals(Set.of(premiere.getId(), autreCommande.getId()),
                idsReservations(reservationRepository.findByOffre_Id(premiereOffre.getId())));
        assertEquals(Set.of(premiere.getId(), seconde.getId()),
                idsReservations(reservationRepository.findByCommandeIdExterne(commande)));
        assertTrue(reservationRepository.findByOffre_Id(UUID.randomUUID()).isEmpty());
        assertTrue(reservationRepository.findByCommandeIdExterne(UUID.randomUUID()).isEmpty());
    }

    @Test
    void retrouveUneReservationParCleEtVerifieSonExistence() {
        OffreProduit offre = enregistrerOffre(UUID.randomUUID(), IdsTest.medicament(), true);
        ReservationOffre reservation = enregistrerReservation(offre, UUID.randomUUID(),
                DATE_REFERENCE, StatutReservation.ACTIVE);
        String cle = reservation.getCleIdempotence();
        String cleAbsente = UUID.randomUUID().toString();
        entityManager.clear();

        assertEquals(reservation.getId(),
                reservationRepository.findByCleIdempotence(cle).orElseThrow().getId());
        assertTrue(reservationRepository.existsByCleIdempotence(cle));
        assertTrue(reservationRepository.findByCleIdempotence(cleAbsente).isEmpty());
        assertFalse(reservationRepository.existsByCleIdempotence(cleAbsente));
    }

    @Test
    void rechercheParStatut() {
        OffreProduit offre = enregistrerOffre(UUID.randomUUID(), IdsTest.medicament(), true);
        ReservationOffre active = enregistrerReservation(offre, UUID.randomUUID(),
                DATE_REFERENCE, StatutReservation.ACTIVE);
        ReservationOffre confirmee = enregistrerReservation(offre, UUID.randomUUID(),
                DATE_REFERENCE, StatutReservation.CONFIRMEE);

        List<ReservationOffre> resultat = reservationRepository.findByStatut(StatutReservation.CONFIRMEE);

        assertTrue(idsReservations(resultat).contains(confirmee.getId()));
        assertFalse(idsReservations(resultat).contains(active.getId()));
        assertTrue(resultat.stream().allMatch(reservation ->
                reservation.getStatut() == StatutReservation.CONFIRMEE));
    }

    @Test
    void rechercheLesReservationsActivesExpireesAvecBorneInclusive() {
        OffreProduit offre = enregistrerOffre(UUID.randomUUID(), IdsTest.medicament(), true);
        ReservationOffre avant = enregistrerReservation(offre, UUID.randomUUID(),
                DATE_REFERENCE.minusSeconds(1), StatutReservation.ACTIVE);
        ReservationOffre exacte = enregistrerReservation(offre, UUID.randomUUID(),
                DATE_REFERENCE, StatutReservation.ACTIVE);
        ReservationOffre future = enregistrerReservation(offre, UUID.randomUUID(),
                DATE_REFERENCE.plusSeconds(1), StatutReservation.ACTIVE);
        ReservationOffre confirmee = enregistrerReservation(offre, UUID.randomUUID(),
                DATE_REFERENCE.minusSeconds(1), StatutReservation.CONFIRMEE);
        ReservationOffre liberee = enregistrerReservation(offre, UUID.randomUUID(),
                DATE_REFERENCE.minusSeconds(1), StatutReservation.LIBEREE);
        ReservationOffre expiree = enregistrerReservation(offre, UUID.randomUUID(),
                DATE_REFERENCE.minusSeconds(1), StatutReservation.EXPIREE);

        List<ReservationOffre> resultat = reservationRepository.findByStatutAndExpireLeLessThanEqual(
                StatutReservation.ACTIVE, DATE_REFERENCE);
        Set<UUID> ids = idsReservations(resultat);

        assertTrue(ids.containsAll(Set.of(avant.getId(), exacte.getId())));
        assertFalse(ids.contains(future.getId()));
        assertFalse(ids.contains(confirmee.getId()));
        assertFalse(ids.contains(liberee.getId()));
        assertFalse(ids.contains(expiree.getId()));
        assertTrue(resultat.stream().allMatch(reservation ->
                reservation.getStatut() == StatutReservation.ACTIVE
                        && !reservation.getExpireLe().isAfter(DATE_REFERENCE)));
        assertEquals(StatutReservation.ACTIVE, avant.getStatut());
        assertEquals(100, offre.getQuantiteDisponible());
    }

    private OffreProduit enregistrerOffre(UUID fournisseur, Long medicament, boolean active) {
        OffreProduit offre = new OffreProduit(medicament, fournisseur,
                new BigDecimal("12.5000"), "EUR", 100);
        offre.setActive(active);
        return offreRepository.saveAndFlush(offre);
    }

    private ReservationOffre enregistrerReservation(OffreProduit offre, UUID commande,
            LocalDateTime expiration, StatutReservation statut) {
        ReservationOffre reservation = new ReservationOffre(offre, commande, 20,
                UUID.randomUUID().toString(), expiration);
        if (statut != StatutReservation.ACTIVE) {
            reservation.changerStatut(statut);
        }
        return reservationRepository.saveAndFlush(reservation);
    }

    private Set<UUID> idsOffres(List<OffreProduit> offres) {
        return offres.stream().map(OffreProduit::getId).collect(Collectors.toSet());
    }

    private Set<UUID> idsReservations(List<ReservationOffre> reservations) {
        return reservations.stream().map(ReservationOffre::getId).collect(Collectors.toSet());
    }
}

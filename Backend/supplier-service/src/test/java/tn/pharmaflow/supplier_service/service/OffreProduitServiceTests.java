package tn.pharmaflow.supplier_service.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import tn.pharmaflow.supplier_service.entity.OffreProduit;
import tn.pharmaflow.supplier_service.entity.ReservationOffre;
import tn.pharmaflow.supplier_service.exception.BusinessException;
import tn.pharmaflow.supplier_service.exception.ConflitConcurrenceException;
import tn.pharmaflow.supplier_service.exception.ResourceNotFoundException;

import static org.junit.jupiter.api.Assertions.*;

class OffreProduitServiceTests extends SupportIntegrationService {
    @Test
    void creeEtConsulteUneOffre() {
        OffreProduit offre = nouvelleOffre(0);
        OffreProduit relue = offres.consulterOffre(offre.getId());
        assertEquals(0, relue.getQuantiteDisponible());
        assertTrue(relue.getActive());
        assertEquals(fournisseur, relue.getFournisseurUserId());
        assertNotNull(relue.getVersion());
    }

    @Test
    void refuseLesDonneesInvalidesSansEcriture() {
        assertThrows(BusinessException.class, () -> offres.creerOffre(tn.pharmaflow.supplier_service.testconfig.IdsTest.medicament(), fournisseur,
                BigDecimal.ZERO, "EUR", 1));
        assertThrows(BusinessException.class, () -> offres.creerOffre(tn.pharmaflow.supplier_service.testconfig.IdsTest.medicament(), fournisseur,
                BigDecimal.ONE, "EUR", -1));
        assertThrows(BusinessException.class, () -> offres.creerOffre(null, fournisseur,
                BigDecimal.ONE, "EUR", 1));
        assertThrows(BusinessException.class, () -> offres.creerOffre(tn.pharmaflow.supplier_service.testconfig.IdsTest.medicament(), fournisseur,
                BigDecimal.ONE, "eur", 1));
        assertTrue(offres.listerOffresFournisseur(fournisseur).isEmpty());
    }

    @Test
    void signaleUneOffreInexistante() {
        assertThrows(ResourceNotFoundException.class, () -> offres.consulterOffre(UUID.randomUUID()));
    }

    @Test
    void listeEtRechercheLesOffres() {
        OffreProduit offre = nouvelleOffre(100);
        assertTrue(offres.listerOffres().stream().anyMatch(o -> o.getId().equals(offre.getId())));
        assertEquals(1, offres.listerOffresFournisseur(fournisseur).size());
        assertEquals(offre.getId(), offres.rechercherParMedicament(offre.getMedicamentIdExterne()).get(0).getId());
        assertTrue(offres.listerOffresActives().stream().anyMatch(o -> o.getId().equals(offre.getId())));
    }

    @Test
    void modifiePrixDeviseStockEtActivite() {
        OffreProduit offre = nouvelleOffre(100);
        offre = offres.modifierPrix(offre.getId(), fournisseur, offre.getVersion(), new BigDecimal("15.2500"));
        offre = offres.modifierDevise(offre.getId(), fournisseur, offre.getVersion(), "TND");
        offre = offres.modifierQuantiteDisponible(offre.getId(), fournisseur, offre.getVersion(), 0);
        offre = offres.desactiverOffre(offre.getId(), fournisseur, offre.getVersion());
        assertFalse(offre.getActive());
        assertFalse(offres.listerOffresActives().stream().anyMatch(o -> o.getFournisseurUserId().equals(fournisseur)));
        offre = offres.activerOffre(offre.getId(), fournisseur, offre.getVersion());
        assertTrue(offre.getActive());
        assertEquals(0, offre.getQuantiteDisponible());
        assertEquals("TND", offre.getDevise());
        assertEquals(0, new BigDecimal("15.2500").compareTo(offre.getPrixUnitaire()));
    }

    @Test
    void annuleUneModificationInvalide() {
        OffreProduit offre = nouvelleOffre(100);
        assertThrows(BusinessException.class, () -> offres.modifierPrix(
                offre.getId(), fournisseur, offre.getVersion(), BigDecimal.ZERO));
        assertThrows(BusinessException.class, () -> offres.modifierQuantiteDisponible(
                offre.getId(), fournisseur, offre.getVersion(), -1));
        assertEquals(100, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
        assertEquals(0, new BigDecimal("12.5000").compareTo(offres.consulterOffre(offre.getId()).getPrixUnitaire()));
    }

    @Test
    void refuseUnAutreFournisseur() {
        OffreProduit offre = nouvelleOffre(100);
        BusinessException erreur = assertThrows(BusinessException.class, () -> offres.modifierPrix(
                offre.getId(), UUID.randomUUID(), offre.getVersion(), BigDecimal.ONE));
        assertEquals("ACCES_INTERDIT", erreur.getCode());
        assertThrows(BusinessException.class, () -> offres.supprimerOffre(
                offre.getId(), UUID.randomUUID(), offre.getVersion()));
    }

    @Test
    void refuseUneVersionPerimee() {
        OffreProduit offre = nouvelleOffre(100);
        offres.modifierPrix(offre.getId(), fournisseur, offre.getVersion(), BigDecimal.ONE);
        assertThrows(ConflitConcurrenceException.class, () -> offres.modifierQuantiteDisponible(
                offre.getId(), fournisseur, offre.getVersion(), 200));
        assertEquals(100, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    void conserveHistoriqueEtDevise() {
        OffreProduit offre = nouvelleOffre(100);
        ReservationOffre reservation = reservationRepository.saveAndFlush(new ReservationOffre(offre,
                UUID.randomUUID(), 20, UUID.randomUUID().toString(), LocalDateTime.now().plusHours(1)));
        BusinessException erreur = assertThrows(BusinessException.class, () -> offres.modifierDevise(
                offre.getId(), fournisseur, offre.getVersion(), "TND"));
        assertEquals("DEVISE_FIGEE", erreur.getCode());
        assertThrows(BusinessException.class, () -> offres.supprimerOffre(
                offre.getId(), fournisseur, offre.getVersion()));
        assertTrue(reservationRepository.existsById(reservation.getId()));
        assertEquals("EUR", offres.consulterOffre(offre.getId()).getDevise());
    }

    @Test
    void supprimeUneOffreSansHistorique() {
        OffreProduit offre = nouvelleOffre(100);
        offres.supprimerOffre(offre.getId(), fournisseur, offre.getVersion());
        assertFalse(offreRepository.existsById(offre.getId()));
    }
}

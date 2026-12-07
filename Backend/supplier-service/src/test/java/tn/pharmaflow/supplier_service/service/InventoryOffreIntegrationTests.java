package tn.pharmaflow.supplier_service.service;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;
import tn.pharmaflow.supplier_service.entity.OffreProduit;
import tn.pharmaflow.supplier_service.exception.ConflitConcurrenceException;
import tn.pharmaflow.supplier_service.exception.InventoryException;
import tn.pharmaflow.supplier_service.messaging.outbox.OutboxRepository;
import tn.pharmaflow.supplier_service.repository.OffreProduitRepository;
import tn.pharmaflow.supplier_service.repository.ReservationOffreRepository;
import tn.pharmaflow.supplier_service.testconfig.InventoryTestConfig;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class InventoryOffreIntegrationTests {
    @Autowired private OffreProduitService offres;
    @Autowired private OffreProduitRepository offreRepository;
    @Autowired private ReservationOffreRepository reservationRepository;
    @Autowired private OutboxRepository outboxRepository;
    @Autowired private InventoryTestConfig.ClientSimule inventory;
    @Autowired private PlatformTransactionManager transactions;
    @Autowired private MockMvc mvc;

    private final UUID fournisseur = UUID.randomUUID();
    private final Set<Long> medicaments = new HashSet<>();

    // Identifiant Long positif, comme les ids du referentiel Pharmacy Inventory.
    private Long medicament() {
        Long id = ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE);
        medicaments.add(id);
        return id;
    }

    private OffreProduit creer(Long medicament) {
        return offres.creerOffre(medicament, fournisseur, new BigDecimal("12.5000"), "EUR", 100);
    }

    @AfterEach
    void nettoyer() {
        new TransactionTemplate(transactions).executeWithoutResult(statut -> {
            for (OffreProduit offre : offreRepository.findByFournisseurUserId(fournisseur)) {
                reservationRepository.deleteAll(reservationRepository.findByOffre_Id(offre.getId()));
                outboxRepository.deleteAll(outboxRepository.findByOffreId(offre.getId()));
                reservationRepository.flush();
                offreRepository.delete(offre);
                offreRepository.flush();
            }
        });
        medicaments.forEach(inventory::retirer);
    }

    @Test
    void verifieAvantEnregistrementSansTransactionDistante() {
        Long id = medicament();
        AtomicInteger appels = new AtomicInteger();
        inventory.definir(id, demande -> {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
            assertTrue(offreRepository.findByFournisseurUserId(fournisseur).isEmpty());
            appels.incrementAndGet();
            return Boolean.TRUE;
        });
        OffreProduit offre = creer(id);
        assertEquals(1, appels.get());
        assertTrue(offreRepository.existsById(offre.getId()));
        assertEquals(id, offre.getMedicamentIdExterne());
    }

    @Test
    void refuseUnMedicamentAbsentSansCreerOffre() {
        Long id = medicament();
        inventory.definir(id, demande -> { throw new InventoryException("MEDICAMENT_INTROUVABLE", 404, 404, "Medicament absent."); });
        assertEquals(404, assertThrows(InventoryException.class, () -> creer(id)).getStatutHttp());
        assertTrue(offreRepository.findByFournisseurUserId(fournisseur).isEmpty());
    }

    @Test
    void refuseUnMedicamentSignaleInexistantParExists() {
        Long id = medicament();
        inventory.definir(id, demande -> Boolean.FALSE);
        InventoryException erreur = assertThrows(InventoryException.class, () -> creer(id));
        assertEquals(404, erreur.getStatutHttp());
        assertEquals("MEDICAMENT_INTROUVABLE", erreur.getCode());
        assertTrue(offreRepository.findByFournisseurUserId(fournisseur).isEmpty());
    }

    @Test
    void refuseUneIndisponibiliteSansCreerOffre() {
        Long id = medicament();
        inventory.definir(id, demande -> { throw new InventoryException("INVENTORY_INDISPONIBLE", 503, 500, "Inventory indisponible."); });
        assertEquals(503, assertThrows(InventoryException.class, () -> creer(id)).getStatutHttp());
        assertTrue(offreRepository.findByFournisseurUserId(fournisseur).isEmpty());
    }

    @Test
    void refuseUneReponseIncorrecteSansCreerOffre() {
        Long id = medicament();
        // Reponse 200 sans booleen exploitable : jamais de succes fictif.
        inventory.definir(id, demande -> null);
        assertEquals(502, assertThrows(InventoryException.class, () -> creer(id)).getStatutHttp());
        assertTrue(offreRepository.findByFournisseurUserId(fournisseur).isEmpty());
    }

    @Test
    void neContactePasInventoryPourDesDonneesLocalesInvalides() {
        Long id = medicament();
        inventory.definir(id, demande -> { throw new AssertionError("Aucun appel distant attendu"); });
        assertThrows(tn.pharmaflow.supplier_service.exception.BusinessException.class, () ->
                offres.creerOffre(id, fournisseur, BigDecimal.ZERO, "EUR", 100));
    }

    @Test
    void refuseUneTransactionAppelanteAvantLaVerification() {
        Long id = medicament();
        AtomicInteger appels = new AtomicInteger();
        inventory.definir(id, demande -> {
            appels.incrementAndGet();
            return Boolean.TRUE;
        });
        assertThrows(IllegalTransactionStateException.class, () ->
                new TransactionTemplate(transactions).executeWithoutResult(statut -> creer(id)));
        assertEquals(0, appels.get());
        assertTrue(offreRepository.findByFournisseurUserId(fournisseur).isEmpty());
    }

    @Test
    void revalideLeMedicamentAvantReactivation() {
        Long id = medicament();
        OffreProduit offre = creer(id);
        OffreProduit inactive = offres.desactiverOffre(offre.getId(), fournisseur, offre.getVersion());
        inventory.definir(id, demande -> { throw new InventoryException("MEDICAMENT_INTROUVABLE", 404, 404, "Medicament absent."); });
        assertThrows(InventoryException.class, () -> offres.activerOffre(offre.getId(), fournisseur, inactive.getVersion()));
        assertFalse(offres.consulterOffre(offre.getId()).getActive());
    }

    @Test
    void recontroleLaVersionApresLeTempsPasseChezInventory() {
        Long id = medicament();
        OffreProduit offre = creer(id);
        OffreProduit inactive = offres.desactiverOffre(offre.getId(), fournisseur, offre.getVersion());
        inventory.definir(id, demande -> {
            new TransactionTemplate(transactions).executeWithoutResult(statut -> {
                OffreProduit concurrente = offreRepository.findById(offre.getId()).orElseThrow();
                concurrente.setQuantiteDisponible(70);
                offreRepository.saveAndFlush(concurrente);
            });
            return Boolean.TRUE;
        });
        assertThrows(ConflitConcurrenceException.class, () -> offres.activerOffre(offre.getId(), fournisseur, inactive.getVersion()));
        OffreProduit relue = offres.consulterOffre(offre.getId());
        assertFalse(relue.getActive());
        assertEquals(70, relue.getQuantiteDisponible());
    }

    @Test
    void traduitDistinctement404502Et503DansApiRest() throws Exception {
        Long id = medicament();
        for (int statut : new int[] {404, 502, 503}) {
            inventory.definir(id, demande -> { throw new InventoryException("TEST_INVENTORY", statut, statut, "Reponse Inventory simulee."); });
            String corps = "{\"medicamentIdExterne\":" + id + ",\"prixUnitaire\":12.5,\"devise\":\"EUR\",\"quantiteDisponible\":100}";
            mvc.perform(post("/api/offres").with(tn.pharmaflow.supplier_service.security.IdentitesTest.fournisseur(fournisseur))
                    .contentType(MediaType.APPLICATION_JSON).content(corps))
                    .andExpect(status().is(statut)).andExpect(jsonPath("$.status").value(statut))
                    .andExpect(jsonPath("$.path").value("/api/offres"))
                    .andExpect(jsonPath("$.trace").doesNotExist());
        }
        assertTrue(offreRepository.findByFournisseurUserId(fournisseur).isEmpty());
    }
}

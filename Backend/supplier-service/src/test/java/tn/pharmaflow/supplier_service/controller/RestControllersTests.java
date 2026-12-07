package tn.pharmaflow.supplier_service.controller;

import java.math.BigDecimal;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;
import tn.pharmaflow.supplier_service.dto.offre.OffreProduitRequestDTO;
import tn.pharmaflow.supplier_service.dto.offre.OffreProduitUpdateDTO;
import tn.pharmaflow.supplier_service.dto.reservation.ReservationOffreRequestDTO;
import tn.pharmaflow.supplier_service.entity.OffreProduit;
import tn.pharmaflow.supplier_service.entity.ReservationOffre;
import tn.pharmaflow.supplier_service.messaging.outbox.OutboxRepository;
import tn.pharmaflow.supplier_service.repository.OffreProduitRepository;
import tn.pharmaflow.supplier_service.repository.ReservationOffreRepository;
import tn.pharmaflow.supplier_service.service.OffreProduitService;
import tn.pharmaflow.supplier_service.service.ReservationOffreService;

import static tn.pharmaflow.supplier_service.security.IdentitesTest.*;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class RestControllersTests {
    @Autowired private MockMvc mvc;
    @Autowired private JsonMapper json;
    @Autowired private OffreProduitService offres;
    @Autowired private ReservationOffreService reservations;
    @Autowired private OffreProduitRepository offreRepository;
    @Autowired private ReservationOffreRepository reservationRepository;
    @Autowired private OutboxRepository outboxRepository;
    @Autowired private PlatformTransactionManager transactions;
    @Autowired private Clock horloge;

    private final UUID fournisseur = UUID.randomUUID();

    private final Set<UUID> fournisseursCrees = new HashSet<>(Set.of(fournisseur));

    @AfterEach
    void nettoyerLesFixturesDuTest() {
        new TransactionTemplate(transactions).executeWithoutResult(statut -> {
            for (UUID proprietaire : fournisseursCrees) {
                for (OffreProduit offre : offreRepository.findByFournisseurUserId(proprietaire)) {
                    reservationRepository.deleteAll(reservationRepository.findByOffre_Id(offre.getId()));
                    outboxRepository.deleteAll(outboxRepository.findByOffreId(offre.getId()));
                    reservationRepository.flush();
                    offreRepository.delete(offre);
                    offreRepository.flush();
                }
            }
        });
    }

    @Test
    void creeUneOffreAvecLocationEtEtagSansChampsJpa() throws Exception {
        MvcResult resultat = mvc.perform(post("/api/offres").with(fournisseur(fournisseur))
                .contentType(MediaType.APPLICATION_JSON).content(corpsCreation(100)))
                .andExpect(status().isCreated()).andExpect(header().string(HttpHeaders.ETAG, "\"0\""))
                .andExpect(jsonPath("$.fournisseurUserId").value(fournisseur.toString()))
                .andExpect(jsonPath("$.active").value(true)).andExpect(jsonPath("$.quantiteDisponible").value(100))
                .andExpect(jsonPath("$.id").isString()).andExpect(jsonPath("$.version").doesNotExist())
                .andExpect(jsonPath("$.reservations").doesNotExist()).andReturn();
        assertEquals("/api/offres/" + identifiant(resultat), resultat.getResponse().getHeader(HttpHeaders.LOCATION));
    }

    @Test
    void consulteUneOffreSansSerialiserLesEntites() throws Exception {
        OffreProduit offre = nouvelleOffre(100);
        mvc.perform(lecture("/api/offres/{id}", offre.getId())).andExpect(status().isOk())
                .andExpect(header().exists(HttpHeaders.ETAG)).andExpect(jsonPath("$.id").value(offre.getId().toString()))
                .andExpect(jsonPath("$.prixUnitaire").value(12.5)).andExpect(jsonPath("$.version").doesNotExist())
                .andExpect(jsonPath("$.reservations").doesNotExist());
    }

    @Test
    void listeEtFiltreParFournisseurMedicamentEtActivite() throws Exception {
        OffreProduit offre = nouvelleOffre(100);
        mvc.perform(lecture("/api/offres")).andExpect(status().isOk()).andExpect(jsonPath("$[*].id", hasItem(offre.getId().toString())));
        mvc.perform(lecture("/api/offres/fournisseur/{id}", fournisseur)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(offre.getId().toString()));
        mvc.perform(lecture("/api/offres/medicament/{id}", offre.getMedicamentIdExterne())).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(offre.getId().toString()));
        offres.desactiverOffre(offre.getId(), fournisseur, offre.getVersion());
        mvc.perform(lecture("/api/offres").param("actives", "true")).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", not(hasItem(offre.getId().toString()))));
    }

    @Test
    void consulteLaDisponibiliteSansReserver() throws Exception {
        OffreProduit offre = nouvelleOffre(20);
        mvc.perform(lecture("/api/offres/{id}/disponibilite", offre.getId()).param("quantite", "20"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.disponible").value(true))
                .andExpect(jsonPath("$.quantiteDisponible").value(20));
        mvc.perform(lecture("/api/offres/{id}/disponibilite", offre.getId()).param("quantite", "21"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.disponible").value(false));
        assertEquals(20, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    void modifieUneOffreAvecIfMatch() throws Exception {
        OffreProduit offre = nouvelleOffre(100);
        String ancienne = etag(offre.getId());
        MvcResult resultat = mvc.perform(put("/api/offres/{id}", offre.getId()).with(fournisseur(fournisseur))
                .header(HttpHeaders.IF_MATCH, ancienne).contentType(MediaType.APPLICATION_JSON)
                .content(corpsModification("15.2500", "TND", 40)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.prixUnitaire").value(15.25))
                .andExpect(jsonPath("$.devise").value("TND")).andExpect(jsonPath("$.quantiteDisponible").value(40))
                .andExpect(jsonPath("$.version").doesNotExist()).andReturn();
        assertNotEquals(ancienne, resultat.getResponse().getHeader(HttpHeaders.ETAG));
    }

    @Test
    void unPutRefuseNeModifiePasPartiellementLePrix() throws Exception {
        OffreProduit offre = nouvelleOffre(100);
        reserver(offre, 20);
        String ancienne = etag(offre.getId());
        mvc.perform(put("/api/offres/{id}", offre.getId()).with(fournisseur(fournisseur))
                .header(HttpHeaders.IF_MATCH, ancienne).contentType(MediaType.APPLICATION_JSON)
                .content(corpsModification("99.0000", "TND", 60))).andExpect(status().isConflict());
        assertEquals(0, new BigDecimal("12.5000").compareTo(offres.consulterOffre(offre.getId()).getPrixUnitaire()));
        assertEquals(80, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
        assertEquals(ancienne, etag(offre.getId()));
    }

    @Test
    void desactivePuisReactiveUneOffre() throws Exception {
        OffreProduit offre = nouvelleOffre(100);
        mvc.perform(patch("/api/offres/{id}/desactivation", offre.getId()).with(fournisseur(fournisseur))
                .header(HttpHeaders.IF_MATCH, etag(offre.getId()))).andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        mvc.perform(lecture("/api/offres/{id}/disponibilite", offre.getId())).andExpect(status().isOk())
                .andExpect(jsonPath("$.disponible").value(false));
        mvc.perform(patch("/api/offres/{id}/activation", offre.getId()).with(fournisseur(fournisseur))
                .header(HttpHeaders.IF_MATCH, etag(offre.getId()))).andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void supprimeUneOffreSansHistorique() throws Exception {
        OffreProduit offre = nouvelleOffre(100);
        mvc.perform(delete("/api/offres/{id}", offre.getId()).with(fournisseur(fournisseur))
                .header(HttpHeaders.IF_MATCH, etag(offre.getId()))).andExpect(status().isNoContent())
                .andExpect(content().string(""));
        mvc.perform(lecture("/api/offres/{id}", offre.getId())).andExpect(status().isNotFound());
    }

    @Test
    void refuseLaSuppressionAvecHistorique() throws Exception {
        OffreProduit offre = nouvelleOffre(100);
        ReservationOffre reservation = reserver(offre, 20);
        mvc.perform(delete("/api/offres/{id}", offre.getId()).with(fournisseur(fournisseur))
                .header(HttpHeaders.IF_MATCH, etag(offre.getId()))).andExpect(status().isConflict());
        assertTrue(reservationRepository.existsById(reservation.getId()));
    }

    @Test
    void retourneDesErreurs404Structurees() throws Exception {
        UUID absent = UUID.randomUUID();
        for (String chemin : List.of("/api/offres/" + absent, "/api/reservations/" + absent,
                "/api/reservations/offre/" + absent)) {
            mvc.perform(lecture(chemin)).andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.timestamp").exists()).andExpect(jsonPath("$.status").value(404))
                    .andExpect(jsonPath("$.error").value("Not Found")).andExpect(jsonPath("$.path").value(chemin))
                    .andExpect(jsonPath("$.message").isString()).andExpect(jsonPath("$.trace").doesNotExist());
        }
    }

    @Test
    void valideLesDonneesDeCreation() throws Exception {
        // Identifiant Inventory 0 : un id Long doit etre strictement positif.
        String invalide = json.writeValueAsString(Map.of("medicamentIdExterne", 0,
                "prixUnitaire", 0, "devise", "eur", "quantiteDisponible", -1));
        mvc.perform(post("/api/offres").with(fournisseur(fournisseur)).contentType(MediaType.APPLICATION_JSON).content(invalide))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message", containsString("prixUnitaire")))
                .andExpect(jsonPath("$.message", containsString("medicamentIdExterne")))
                .andExpect(jsonPath("$.message", containsString("devise")))
                .andExpect(jsonPath("$.message", containsString("quantiteDisponible")));
        mvc.perform(post("/api/offres").with(fournisseur(fournisseur)).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        assertTrue(offreRepository.findByFournisseurUserId(fournisseur).isEmpty());
    }

    @Test
    void refuseIdVersionEtProprietaireDansLeJson() throws Exception {
        for (String champ : List.of("id", "version", "fournisseurUserId")) {
            var corps = new java.util.LinkedHashMap<String, Object>();
            corps.put("medicamentIdExterne", tn.pharmaflow.supplier_service.testconfig.IdsTest.medicament());
            corps.put("prixUnitaire", 12);
            corps.put("devise", "EUR");
            corps.put("quantiteDisponible", 100);
            corps.put(champ, champ.equals("version") ? 999 : UUID.randomUUID().toString());
            mvc.perform(post("/api/offres").with(fournisseur(fournisseur)).contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(corps))).andExpect(status().isBadRequest());
        }
        assertTrue(offreRepository.findByFournisseurUserId(fournisseur).isEmpty());
    }

    @Test
    void refuseJsonMalformeUuidInvalideEtQuantiteDecimale() throws Exception {
        mvc.perform(post("/api/offres").with(fournisseur(fournisseur)).contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest());
        mvc.perform(lecture("/api/offres/pas-un-uuid")).andExpect(status().isBadRequest());
        mvc.perform(lecture("/api/offres/medicament/pas-un-nombre")).andExpect(status().isBadRequest());
        mvc.perform(post("/api/offres").with(fournisseur(fournisseur)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"medicamentIdExterne\":" + tn.pharmaflow.supplier_service.testconfig.IdsTest.medicament()
                        + ",\"prixUnitaire\":1,\"devise\":\"EUR\",\"quantiteDisponible\":2.5}"))
                .andExpect(status().isBadRequest());
        // Un ancien identifiant UUID n'est plus accepte : Inventory utilise des ids Long.
        mvc.perform(post("/api/offres").with(fournisseur(fournisseur)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"medicamentIdExterne\":\"" + UUID.randomUUID()
                        + "\",\"prixUnitaire\":1,\"devise\":\"EUR\",\"quantiteDisponible\":2}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void exigeIfMatchEtRefuseUnEtagDepasse() throws Exception {
        OffreProduit offre = nouvelleOffre(100);
        String ancien = etag(offre.getId());
        mvc.perform(put("/api/offres/{id}", offre.getId()).with(fournisseur(fournisseur)).contentType(MediaType.APPLICATION_JSON)
                .content(corpsModification("15", "EUR", 100))).andExpect(status().isBadRequest());
        mvc.perform(patch("/api/offres/{id}/desactivation", offre.getId()).with(fournisseur(fournisseur))
                .header(HttpHeaders.IF_MATCH, "W/\"0\"")).andExpect(status().isBadRequest());
        mvc.perform(patch("/api/offres/{id}/desactivation", offre.getId()).with(fournisseur(fournisseur))
                .header(HttpHeaders.IF_MATCH, ancien)).andExpect(status().isOk());
        mvc.perform(patch("/api/offres/{id}/activation", offre.getId()).with(fournisseur(fournisseur))
                .header(HttpHeaders.IF_MATCH, ancien)).andExpect(status().isPreconditionFailed())
                .andExpect(jsonPath("$.status").value(412));
        assertFalse(offres.consulterOffre(offre.getId()).getActive());
    }

    @Test
    void unUuidDansUnEnTeteNeCreePasUneIdentite() throws Exception {
        mvc.perform(post("/api/offres").header("X-Fournisseur-Id", fournisseur.toString())
                .contentType(MediaType.APPLICATION_JSON).content(corpsCreation(100)))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401));
        mvc.perform(post("/api/offres").principal(() -> "identite-invalide")
                .contentType(MediaType.APPLICATION_JSON).content(corpsCreation(100)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void refuseLaModificationParUnAutrePrincipal() throws Exception {
        OffreProduit offre = nouvelleOffre(100);
        mvc.perform(put("/api/offres/{id}", offre.getId()).with(fournisseur(UUID.randomUUID()))
                .header(HttpHeaders.IF_MATCH, etag(offre.getId())).contentType(MediaType.APPLICATION_JSON)
                .content(corpsModification("99", "EUR", 1))).andExpect(status().isForbidden());
        assertEquals(100, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    void creeUneReservationAvecReponsePlate() throws Exception {
        OffreProduit offre = nouvelleOffre(100);
        MvcResult resultat = mvc.perform(post("/api/reservations").with(order())
                .contentType(MediaType.APPLICATION_JSON).content(corpsReservation(offre, 20)))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.offreId").value(offre.getId().toString()))
                .andExpect(jsonPath("$.quantite").value(20)).andExpect(jsonPath("$.statut").value("ACTIVE"))
                .andExpect(jsonPath("$.offre").doesNotExist()).andExpect(jsonPath("$.version").doesNotExist()).andReturn();
        assertEquals("/api/reservations/" + identifiant(resultat), resultat.getResponse().getHeader(HttpHeaders.LOCATION));
        assertEquals(80, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    void confirmeEtRefuseLaLiberationConfirmee() throws Exception {
        OffreProduit offre = nouvelleOffre(100);
        ReservationOffre reservation = reserver(offre, 20);
        for (int repetition = 0; repetition < 2; repetition++) {
            mvc.perform(post("/api/reservations/{id}/confirmation", reservation.getId()).with(order()))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("CONFIRMEE"));
        }
        mvc.perform(post("/api/reservations/{id}/liberation", reservation.getId()).with(order()))
                .andExpect(status().isConflict());
        assertEquals(80, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    void libereDeuxFoisSansDoublerLeStock() throws Exception {
        OffreProduit offre = nouvelleOffre(100);
        ReservationOffre reservation = reserver(offre, 20);
        for (int repetition = 0; repetition < 2; repetition++) {
            mvc.perform(post("/api/reservations/{id}/liberation", reservation.getId()).with(order()))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("LIBEREE"));
        }
        assertEquals(100, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    void rejoueUneCreationIdempotenteEtRefuseUnAutreContenu() throws Exception {
        OffreProduit offre = nouvelleOffre(100);
        ReservationOffreRequestDTO requete = requeteReservation(offre, 20);
        MvcResult premiere = mvc.perform(post("/api/reservations").with(order())
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(requete)))
                .andExpect(status().isCreated()).andReturn();
        mvc.perform(post("/api/reservations").with(order()).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(requete))).andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(identifiant(premiere).toString()));
        ReservationOffreRequestDTO autre = new ReservationOffreRequestDTO(offre.getId(), requete.commandeIdExterne(),
                30, requete.cleIdempotence(), requete.expireLe());
        mvc.perform(post("/api/reservations").with(order()).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(autre))).andExpect(status().isConflict());
        assertEquals(80, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
        assertEquals(1, reservationRepository.findByOffre_Id(offre.getId()).size());
    }

    @Test
    void traduitLesErreursMetierDeReservation() throws Exception {
        OffreProduit offre = nouvelleOffre(10);
        mvc.perform(post("/api/reservations").with(order()).contentType(MediaType.APPLICATION_JSON)
                .content(corpsReservation(offre, 20))).andExpect(status().isConflict());
        mvc.perform(post("/api/reservations").with(order()).contentType(MediaType.APPLICATION_JSON)
                .content(corpsReservation(offre, 0))).andExpect(status().isBadRequest());
        offres.desactiverOffre(offre.getId(), fournisseur, offre.getVersion());
        mvc.perform(post("/api/reservations").with(order()).contentType(MediaType.APPLICATION_JSON)
                .content(corpsReservation(offre, 1))).andExpect(status().isConflict());
        assertEquals(10, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    void consulteEtRechercheLesReservationsSansBoucleJson() throws Exception {
        OffreProduit offre = nouvelleOffre(100);
        ReservationOffre reservation = reserver(offre, 20);
        mvc.perform(lecture("/api/reservations/{id}", reservation.getId())).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(reservation.getId().toString()))
                .andExpect(jsonPath("$.offreId").value(offre.getId().toString()))
                .andExpect(jsonPath("$.offre").doesNotExist()).andExpect(jsonPath("$.version").doesNotExist());
        for (String chemin : List.of("/api/reservations", "/api/reservations/offre/" + offre.getId(),
                "/api/reservations/commande/" + reservation.getCommandeIdExterne())) {
            mvc.perform(lecture(chemin)).andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].id", hasItem(reservation.getId().toString())));
        }
    }

    @Test
    void exigeUnPrincipalPourLesEcrituresDeReservation() throws Exception {
        OffreProduit offre = nouvelleOffre(100);
        ReservationOffre reservation = reserver(offre, 20);
        mvc.perform(post("/api/reservations").contentType(MediaType.APPLICATION_JSON)
                .content(corpsReservation(offre, 1))).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/reservations/{id}/confirmation", reservation.getId())).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/reservations/{id}/liberation", reservation.getId())).andExpect(status().isUnauthorized());
        assertEquals(80, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    void refuseLeStatutEtLaVersionDansLaCreationDeReservation() throws Exception {
        OffreProduit offre = nouvelleOffre(100);
        String corps = corpsReservation(offre, 20);
        for (String addition : List.of("\"statut\":\"CONFIRMEE\"", "\"version\":10", "\"id\":\"" + UUID.randomUUID() + "\"")) {
            mvc.perform(post("/api/reservations").with(order()).contentType(MediaType.APPLICATION_JSON)
                    .content(corps.substring(0, corps.length() - 1) + "," + addition + "}"))
                    .andExpect(status().isBadRequest());
        }
        assertEquals(100, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    void valideQuantiteDisponibiliteEtConserveLesErreursHttpStandards() throws Exception {
        OffreProduit offre = nouvelleOffre(100);
        mvc.perform(lecture("/api/offres/{id}/disponibilite", offre.getId()).param("quantite", "0"))
                .andExpect(status().isBadRequest());
        mvc.perform(lecture("/api/route-inconnue")).andExpect(status().isForbidden()).andExpect(jsonPath("$.status").value(403));
        mvc.perform(patch("/api/reservations/{id}", UUID.randomUUID()).with(order())).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    private OffreProduit nouvelleOffre(int stock) {
        return offres.creerOffre(tn.pharmaflow.supplier_service.testconfig.IdsTest.medicament(), fournisseur, new BigDecimal("12.5000"), "EUR", stock);
    }

    private ReservationOffre reserver(OffreProduit offre, int quantite) {
        var requete = requeteReservation(offre, quantite);
        return reservations.creerReservation(requete.offreId(), requete.commandeIdExterne(),
                requete.quantite(), requete.cleIdempotence(), requete.expireLe());
    }

    private ReservationOffreRequestDTO requeteReservation(OffreProduit offre, int quantite) {
        return new ReservationOffreRequestDTO(offre.getId(), UUID.randomUUID(), quantite,
                UUID.randomUUID().toString(), LocalDateTime.now(horloge).plusHours(1));
    }

    private String corpsReservation(OffreProduit offre, int quantite) throws Exception {
        return json.writeValueAsString(requeteReservation(offre, quantite));
    }

    private String corpsCreation(int stock) throws Exception {
        return json.writeValueAsString(new OffreProduitRequestDTO(tn.pharmaflow.supplier_service.testconfig.IdsTest.medicament(), new BigDecimal("12.5000"), "EUR", stock));
    }

    private String corpsModification(String prix, String devise, int stock) throws Exception {
        return json.writeValueAsString(new OffreProduitUpdateDTO(new BigDecimal(prix), devise, stock));
    }

    private String etag(UUID id) throws Exception {
        return mvc.perform(lecture("/api/offres/{id}", id)).andExpect(status().isOk())
                .andReturn().getResponse().getHeader(HttpHeaders.ETAG);
    }

    private UUID identifiant(MvcResult resultat) throws Exception {
        return UUID.fromString(json.readTree(resultat.getResponse().getContentAsString()).get("id").stringValue());
    }
}

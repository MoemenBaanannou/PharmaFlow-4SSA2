package tn.pharmaflow.supplier_service.controller;

import java.math.BigDecimal;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;
import tn.pharmaflow.supplier_service.dto.reservation.ReservationOffreCreationDTO;
import tn.pharmaflow.supplier_service.entity.OffreProduit;
import tn.pharmaflow.supplier_service.entity.ReservationOffre;
import tn.pharmaflow.supplier_service.messaging.outbox.OutboxRepository;
import tn.pharmaflow.supplier_service.repository.OffreProduitRepository;
import tn.pharmaflow.supplier_service.repository.ReservationOffreRepository;
import tn.pharmaflow.supplier_service.service.OffreProduitService;
import tn.pharmaflow.supplier_service.service.ReservationOffreService;

import static tn.pharmaflow.supplier_service.security.IdentitesTest.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class ReservationCrudRestTests {
    @Autowired private MockMvc mvc;
    @Autowired private JsonMapper json;
    @Autowired private Clock horloge;
    @Autowired private OffreProduitService offres;
    @Autowired private ReservationOffreService reservations;
    @Autowired private OffreProduitRepository offreRepository;
    @Autowired private ReservationOffreRepository reservationRepository;
    @Autowired private OutboxRepository outboxRepository;
    @Autowired private PlatformTransactionManager transactions;
    private final UUID fournisseur = UUID.randomUUID();


    @AfterEach
    void nettoyerLesFixturesEtLeursArchives() {
        new TransactionTemplate(transactions).executeWithoutResult(statut -> {
            for (var offre : offreRepository.findByFournisseurUserId(fournisseur)) {
                reservationRepository.deleteAll(reservationRepository.findByOffre_Id(offre.getId()));
                outboxRepository.deleteAll(outboxRepository.findByOffreId(offre.getId()));
                reservationRepository.flush();
                offreRepository.delete(offre);
                offreRepository.flush();
            }
        });
    }

    private OffreProduit offre() {
        return offres.creerOffre(tn.pharmaflow.supplier_service.testconfig.IdsTest.medicament(), fournisseur, new BigDecimal("12.5000"), "TND", 100);
    }

    private ReservationOffre reserver(OffreProduit offre) {
        return reservations.creerReservation(offre.getId(), UUID.randomUUID(), 20, UUID.randomUUID().toString(),
                LocalDateTime.now(horloge).plusHours(1));
    }

    private String etag(UUID reservation) throws Exception {
        return mvc.perform(lecture("/api/reservations/{id}", reservation)).andExpect(status().isOk())
                .andReturn().getResponse().getHeader("ETag");
    }

    @Test
    void exposeLaCreationImbriqueeEtLaliasLibererDuContratInitial() throws Exception {
        var offre = offre();
        var requete = new ReservationOffreCreationDTO(UUID.randomUUID(), 20, UUID.randomUUID().toString(),
                LocalDateTime.now(horloge).plusHours(1));
        var resultat = mvc.perform(post("/api/offres/{id}/reservations", offre.getId()).with(order())
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(requete)))
                .andExpect(status().isCreated()).andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.offreId").value(offre.getId().toString())).andReturn();
        UUID id = UUID.fromString(json.readTree(resultat.getResponse().getContentAsString()).get("id").stringValue());
        for (int repetition = 0; repetition < 2; repetition++) {
            mvc.perform(post("/api/reservations/{id}/liberer", id).with(order()))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.statut").value("LIBEREE"));
        }
        assertEquals(100, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
        String interdit = json.writeValueAsString(requete).replaceFirst("\\{", "{\"offreId\":\"" + UUID.randomUUID() + "\",");
        mvc.perform(post("/api/offres/{id}/reservations", offre.getId()).with(order())
                .contentType(MediaType.APPLICATION_JSON).content(interdit)).andExpect(status().isBadRequest());
    }

    @Test
    void modifieLaQuantiteAvecEtagSansPermettreDeChangerLesIdentifiants() throws Exception {
        var offre = offre();
        var reservation = reserver(offre);
        mvc.perform(put("/api/reservations/{id}", reservation.getId()).with(order()).header("If-Match", etag(reservation.getId()))
                .contentType(MediaType.APPLICATION_JSON).content("{\"quantite\":30}"))
                .andExpect(status().isOk()).andExpect(header().exists("ETag"))
                .andExpect(jsonPath("$.quantite").value(30)).andExpect(jsonPath("$.version").doesNotExist())
                .andExpect(jsonPath("$.quantiteInitiale").doesNotExist());
        for (String contenu : new String[]{"{\"quantite\":0}", "{\"quantite\":2.5}",
                "{\"quantite\":10,\"statut\":\"CONFIRMEE\"}", "{\"quantite\":10,\"cleIdempotence\":\"autre\"}"}) {
            mvc.perform(put("/api/reservations/{id}", reservation.getId()).with(order())
                    .header("If-Match", etag(reservation.getId())).contentType(MediaType.APPLICATION_JSON).content(contenu))
                    .andExpect(status().isBadRequest());
        }
        assertEquals(70, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    void supprimeAvec204Puis404EnConservantLaCleEtLeStock() throws Exception {
        var offre = offre();
        var reservation = reserver(offre);
        String version = etag(reservation.getId());
        mvc.perform(delete("/api/reservations/{id}", reservation.getId()).with(order()).header("If-Match", version))
                .andExpect(status().isNoContent()).andExpect(content().string(""));
        mvc.perform(lecture("/api/reservations/{id}", reservation.getId())).andExpect(status().isNotFound());
        mvc.perform(delete("/api/reservations/{id}", reservation.getId()).with(order()).header("If-Match", version))
                .andExpect(status().isNotFound());
        assertTrue(reservationRepository.existsById(reservation.getId()));
        assertNotNull(reservationRepository.findById(reservation.getId()).orElseThrow().getSupprimeLe());
        assertEquals(100, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    void refuseLaModificationEtLaSuppressionDuneReservationConfirmee() throws Exception {
        var offre = offre();
        var reservation = reserver(offre);
        reservations.confirmerReservation(reservation.getId());
        String version = etag(reservation.getId());
        mvc.perform(put("/api/reservations/{id}", reservation.getId()).with(order()).header("If-Match", version)
                .contentType(MediaType.APPLICATION_JSON).content("{\"quantite\":30}")).andExpect(status().isConflict());
        mvc.perform(delete("/api/reservations/{id}", reservation.getId()).with(order()).header("If-Match", version))
                .andExpect(status().isConflict());
        assertEquals(80, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test
    void exigePrincipalEtIfMatchEtRefuseUneVersionPerimee() throws Exception {
        var offre = offre();
        var reservation = reserver(offre);
        String ancien = etag(reservation.getId());
        mvc.perform(put("/api/reservations/{id}", reservation.getId()).header("If-Match", ancien)
                .contentType(MediaType.APPLICATION_JSON).content("{\"quantite\":30}")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/reservations/{id}", reservation.getId()).header("If-Match", ancien))
                .andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/reservations/{id}", reservation.getId()).with(order()))
                .andExpect(status().isBadRequest());
        reservations.modifierReservation(reservation.getId(), reservation.getVersion(), 30);
        mvc.perform(put("/api/reservations/{id}", reservation.getId()).with(order()).header("If-Match", ancien)
                .contentType(MediaType.APPLICATION_JSON).content("{\"quantite\":10}")).andExpect(status().isPreconditionFailed());
        mvc.perform(delete("/api/reservations/{id}", reservation.getId()).with(order()).header("If-Match", ancien))
                .andExpect(status().isPreconditionFailed());
        assertEquals(70, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }
}

package tn.esprit.pharmflow.claimsreturnsservice.e2e;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tn.esprit.pharmflow.claimsreturnsservice.client.DeliveryClient;
import tn.esprit.pharmflow.claimsreturnsservice.client.InventoryClient;
import tn.esprit.pharmflow.claimsreturnsservice.client.OrderClient;
import tn.esprit.pharmflow.claimsreturnsservice.client.SupplierClient;
import tn.esprit.pharmflow.claimsreturnsservice.client.dto.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Full scenario through the REST API (local profile: H2, header-based user, logged events).
 * Only the Feign clients are mocked; gateways, Resilience4j, services and JPA are real.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"local", "test"})
class ClaimScenarioE2ETest {

    static final UUID PHARMACIE = UUID.fromString("aaaaaaaa-0000-0000-0000-000000000001");
    static final UUID FOURNISSEUR = UUID.fromString("bbbbbbbb-0000-0000-0000-000000000001");
    static final UUID COMMANDE = UUID.fromString("cccccccc-0000-0000-0000-000000000001");
    static final UUID LC_DOLIPRANE = UUID.fromString("dddddddd-0000-0000-0000-000000000001");
    static final UUID LC_AMOXICILLINE = UUID.fromString("dddddddd-0000-0000-0000-000000000002");
    static final UUID COMMANDE_REMPLACEMENT = UUID.fromString("eeeeeeee-0000-0000-0000-000000000001");

    @Autowired MockMvc mvc;

    @MockitoBean OrderClient orderClient;
    @MockitoBean DeliveryClient deliveryClient;
    @MockitoBean InventoryClient inventoryClient;
    @MockitoBean SupplierClient supplierClient;

    @BeforeEach
    void otherServices() {
        when(orderClient.getCommande(COMMANDE)).thenReturn(new CommandeDto(COMMANDE, PHARMACIE, FOURNISSEUR,
                "LIVREE", LocalDateTime.now().minusDays(4), List.of(
                new LigneCommandeDto(LC_DOLIPRANE, UUID.randomUUID(), "Doliprane 1000mg", 20, new BigDecimal("4.200")),
                new LigneCommandeDto(LC_AMOXICILLINE, UUID.randomUUID(), "Amoxicilline 500mg", 10, new BigDecimal("1.500")))));
        when(deliveryClient.getLivraisonParCommande(COMMANDE))
                .thenReturn(new LivraisonDto("LIV-42", COMMANDE, "LIVREE", LocalDateTime.now().minusDays(1)));
        when(inventoryClient.getLot(any())).thenAnswer(inv -> new LotDto(UUID.randomUUID(), inv.getArgument(0),
                LocalDate.now().plusYears(1), 100, "DISPONIBLE"));
        when(supplierClient.verifierFournisseur(FOURNISSEUR))
                .thenReturn(new FournisseurVerificationDto(FOURNISSEUR, "MedSupply", "ACTIF"));
        when(orderClient.creerCommandeRemplacement(any()))
                .thenReturn(new CommandeRemplacementResponse(COMMANDE_REMPLACEMENT, "CREEE"));
    }

    @Test
    void createSubmitPartialContestArbitrateReturnCreditClose() throws Exception {
        // 1. Pharmacy creates the claim and adds two lines
        String claim = body(pharmacie(post("/api/claims")).content(json("""
                {"commandeId":"%s","motifGeneral":"Damaged boxes and missing items",
                 "preuveUrl":"https://photos.example/rec-1.jpg"}""".formatted(COMMANDE))), 201);
        String id = JsonPath.read(claim, "$.id");

        String avecLigne1 = body(pharmacie(post("/api/claims/{id}/lignes", id)).content(json("""
                {"ligneCommandeId":"%s","numeroLot":"LOT-DOL-01","type":"ENDOMMAGE","quantiteReclamee":5}"""
                .formatted(LC_DOLIPRANE))), 201);
        String ligneDoliprane = JsonPath.read(avecLigne1, "$.lignes[0].id");
        String avecLignes = body(pharmacie(post("/api/claims/{id}/lignes", id)).content(json("""
                {"ligneCommandeId":"%s","numeroLot":"LOT-AMX-07","type":"MANQUANT","quantiteReclamee":2}"""
                .formatted(LC_AMOXICILLINE))), 201);
        String ligneAmoxicilline = JsonPath.<List<String>>read(avecLignes, "$.lignes[?(@.type=='MANQUANT')].id").get(0);

        // The damaged boxes: credit note after return instead of a replacement
        mvc.perform(pharmacie(put("/api/claims/{id}/lignes/{l}/issue", id, ligneDoliprane))
                        .content(json("{\"issue\":\"RETOUR_AVOIR\"}")))
                .andExpect(status().isOk());

        // 2. Submit
        expectStatut(pharmacie(post("/api/claims/{id}/soumettre", id)), "SOUMISE");

        // 3. Supplier: partial decision
        expectStatut(fournisseur(post("/api/claims/{id}/prise-en-charge", id)), "EN_COURS");
        expectStatut(fournisseur(post("/api/claims/{id}/decision", id)).content(json("""
                {"commentaire":"Only 3 boxes look damaged","lignes":[
                  {"ligneId":"%s","quantiteAcceptee":3},
                  {"ligneId":"%s","quantiteAcceptee":0,"motifRefus":"Delivery note shows full quantity"}]}"""
                .formatted(ligneDoliprane, ligneAmoxicilline))), "PARTIELLEMENT_ACCEPTEE");

        // 4. Pharmacy contests
        expectStatut(pharmacie(post("/api/claims/{id}/contester", id))
                .content(json("{\"motif\":\"Photos show 5 damaged boxes and 2 missing\"}")), "EN_LITIGE");

        // 5. Admin arbitration (final): everything accepted -> credit pending, return authorization, replacement
        String arbitree = body(admin(post("/api/claims/{id}/arbitrer", id)).content(json("""
                {"commentaire":"Evidence is convincing","lignes":[
                  {"ligneId":"%s","quantiteAcceptee":5},{"ligneId":"%s","quantiteAcceptee":2}]}"""
                .formatted(ligneDoliprane, ligneAmoxicilline))), 200);
        String retourId = JsonPath.read(arbitree, "$.retour.id");
        String ligneRetourId = JsonPath.read(arbitree, "$.retour.lignes[0].id");
        mvc.perform(admin(get("/api/claims/{id}", id)))
                .andExpect(jsonPath("$.statut").value("ACCEPTEE"))
                .andExpect(jsonPath("$.remplacements[0].statut").value("CREEE"))
                .andExpect(jsonPath("$.remplacements[0].commandeRemplacementId").value(COMMANDE_REMPLACEMENT.toString()))
                .andExpect(jsonPath("$.avoirs[0].statut").value("EN_ATTENTE"))
                .andExpect(jsonPath("$.retour.statut").value("RETOUR_ACCEPTE"));

        // A decided claim cannot be contested a second time
        mvc.perform(pharmacie(post("/api/claims/{id}/contester", id)).content(json("{\"motif\":\"again\"}")))
                .andExpect(status().isConflict());

        // 6. Pharmacy hands the boxes to the driver, supplier counts only 4 of 5
        mvc.perform(pharmacie(post("/api/claims/returns/{r}/remise", retourId)))
                .andExpect(jsonPath("$.statut").value("REMIS_AU_LIVREUR"));
        mvc.perform(fournisseur(post("/api/claims/returns/{r}/reception", retourId)).content(json("""
                        {"lignes":[{"ligneRetourId":"%s","quantiteRecue":4}]}""".formatted(ligneRetourId))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("VERIFIE_NON_CONFORME"));

        // 7. Credit issued for the received quantity (4 x 4.200) and the claim is closed
        mvc.perform(pharmacie(get("/api/claims/{id}", id)))
                .andExpect(jsonPath("$.statut").value("CLOTUREE"))
                .andExpect(jsonPath("$.avoirs[0].statut").value("EMIS"))
                .andExpect(jsonPath("$.avoirs[0].montant").value(16.8))
                .andExpect(jsonPath("$.decisions", hasSize(2)));
        mvc.perform(pharmacie(get("/api/claims/credits")))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].montant").value(16.8));

        // Closed claims are read-only
        mvc.perform(pharmacie(post("/api/claims/{id}/annuler", id))).andExpect(status().isConflict());
    }

    @Test
    void errors_areProblemDetails() throws Exception {
        mvc.perform(pharmacie(get("/api/claims/{id}", UUID.randomUUID())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Resource not found"));
        mvc.perform(pharmacie(post("/api/claims")).content(json("{}")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("commandeId")));
        mvc.perform(fournisseur(post("/api/claims")).content(json("{\"commandeId\":\"%s\"}".formatted(COMMANDE))))
                .andExpect(status().isForbidden());
    }

    // ------------------------------------------------------------ helpers

    private MockHttpServletRequestBuilder pharmacie(MockHttpServletRequestBuilder b) {
        return b.contentType(MediaType.APPLICATION_JSON).header("X-User-Role", "PHARMACIEN").header("X-User-Id", "pharmacien-1")
                .header("X-Pharmacie-Id", PHARMACIE.toString());
    }

    private MockHttpServletRequestBuilder fournisseur(MockHttpServletRequestBuilder b) {
        return b.contentType(MediaType.APPLICATION_JSON).header("X-User-Role", "FOURNISSEUR").header("X-User-Id", "fournisseur-1")
                .header("X-Fournisseur-Id", FOURNISSEUR.toString());
    }

    private MockHttpServletRequestBuilder admin(MockHttpServletRequestBuilder b) {
        return b.contentType(MediaType.APPLICATION_JSON).header("X-User-Role", "ADMIN").header("X-User-Id", "admin-1");
    }

    private String json(String s) {
        return s;
    }

    private String body(MockHttpServletRequestBuilder request, int expectedStatus) throws Exception {
        return perform(request).andExpect(status().is(expectedStatus)).andReturn().getResponse().getContentAsString();
    }

    private void expectStatut(MockHttpServletRequestBuilder request, String statut) throws Exception {
        perform(request).andExpect(status().isOk()).andExpect(jsonPath("$.statut").value(statut));
    }

    private ResultActions perform(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.contentType(MediaType.APPLICATION_JSON).header(HttpHeaders.ACCEPT, "application/json"));
    }
}

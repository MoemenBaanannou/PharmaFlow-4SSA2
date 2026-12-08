package tn.pharmaflow.supplier_service;

import java.math.BigDecimal;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import tn.pharmaflow.supplier_service.client.EmergencyProposalClient;
import tn.pharmaflow.supplier_service.client.EmergencyProposalClient.EmergencyRequest;
import tn.pharmaflow.supplier_service.client.EmergencyProposalClient.ProposalRequest;
import tn.pharmaflow.supplier_service.client.EmergencyProposalClient.ProposalResponse;
import tn.pharmaflow.supplier_service.repository.OffreProduitRepository;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "spring.datasource.url=jdbc:h2:mem:supplier-offers",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
class SupplierServiceApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private OffreProduitRepository offers;

    @MockitoBean
    private EmergencyProposalClient emergency;

    @Test
    void publishesTheSupplierOpenApiDocument() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.servers[0].url").value("/"))
                .andExpect(jsonPath("$.paths['/api/suppliers/offers'].get").exists());
    }

    @BeforeEach
    void clearOffers() {
        offers.deleteAll();
    }

    @Test
    void listsOnlyOffersWithEnoughStockAndReflectsUpdatesAndDeletion() throws Exception {
        createOffer(2, 20);
        createOffer(3, 100);
        long offerId = createOffer(2, 40);

        mockMvc.perform(get("/api/suppliers/offers").param("medicamentId", "2").param("quantite", "25"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].offreId").value(offerId));

        mockMvc.perform(put("/api/suppliers/offers/{id}", offerId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"quantiteDisponible":10,"prixUnitaire":8.5}
                                """))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/suppliers/offers").param("medicamentId", "2").param("quantite", "25"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(delete("/api/suppliers/offers/{id}", offerId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/suppliers/offers/{id}", offerId))
                .andExpect(status().isNotFound());
    }

    @Test
    void forwardsAProposalOnlyWhenTheRequestedMedicationHasAMatchingOffer() throws Exception {
        String body = """
                {"fournisseurUserId":3,"quantiteProposee":25,"prixUnitaire":8.75}
                """;
        ProposalRequest proposal = new ProposalRequest(3L, 25, new BigDecimal("8.75"));
        when(emergency.findRequest(5L)).thenReturn(new EmergencyRequest(2L));
        createOffer(3, 100);
        createOffer(2, 20);

        mockMvc.perform(post("/api/suppliers/emergencies/5/proposals")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict());
        verify(emergency, never()).submit(5L, proposal);

        long offerId = createOffer(2, 40);
        mockMvc.perform(patch("/api/suppliers/offers/{id}/status", offerId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
        mockMvc.perform(get("/api/suppliers/offers/catalog").param("fournisseurUserId", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[2].offreId").value(offerId))
                .andExpect(jsonPath("$[2].active").value(false));
        mockMvc.perform(get("/api/suppliers/offers/catalog").param("fournisseurUserId", "99"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(get("/api/suppliers/offers").param("medicamentId", "2").param("quantite", "25"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(post("/api/suppliers/emergencies/5/proposals")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict());

        mockMvc.perform(patch("/api/suppliers/offers/{id}/status", offerId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));
        when(emergency.submit(5L, proposal))
                .thenReturn(new ProposalResponse(7L, 5L, 3L, 25, proposal.prixUnitaire(), "SOUMISE"));

        mockMvc.perform(post("/api/suppliers/emergencies/5/proposals")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.statut").value("SOUMISE"));

        verify(emergency).submit(5L, proposal);
    }

    private long createOffer(long medicationId, int quantity) throws Exception {
        String body = mockMvc.perform(post("/api/suppliers/offers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"medicamentId":%d,"fournisseurUserId":3,"quantiteDisponible":%d,"prixUnitaire":8.75}
                                """.formatted(medicationId, quantity)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Number id = JsonPath.read(body, "$.offreId");
        return id.longValue();
    }
}

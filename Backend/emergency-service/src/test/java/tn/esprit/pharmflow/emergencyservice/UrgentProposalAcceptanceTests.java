package tn.esprit.pharmflow.emergencyservice;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.List;

import com.jayway.jsonpath.JsonPath;
import feign.FeignException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import tn.esprit.pharmflow.emergencyservice.client.PharmacistSessionClient;
import tn.esprit.pharmflow.emergencyservice.client.PharmacistSessionClient.Pharmacist;
import tn.esprit.pharmflow.emergencyservice.client.SupplierClient;
import tn.esprit.pharmflow.emergencyservice.client.UrgentOrderClient;
import tn.esprit.pharmflow.emergencyservice.client.UrgentOrderClient.OrderReference;
import tn.esprit.pharmflow.emergencyservice.client.UrgentOrderClient.OrderRequest;
import tn.esprit.pharmflow.emergencyservice.dto.OffreDisponibleResponse;

@SpringBootTest(properties = {
        "eureka.client.enabled=false", "emergency.messaging.publish-enabled=false",
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "spring.datasource.url=jdbc:h2:mem:proposal-acceptance", "spring.datasource.username=sa",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
class UrgentProposalAcceptanceTests {

    private static final String ACCEPT = "/api/users/pharmacists/emergencies/{id}/proposals/{proposalId}/accept";
    private static final String OWNER = "PHARMFLOW_ADMIN_SESSION=sample-owner";
    private static final String OTHER = "PHARMFLOW_ADMIN_SESSION=sample-other";
    private static final String TERMS = """
            {"quantiteProposee":20,"prixUnitaire":8.7525}
            """;

    @Autowired
    MockMvc mvc;
    @MockitoBean
    PharmacistSessionClient users;
    @MockitoBean
    SupplierClient supplier;
    @MockitoBean
    UrgentOrderClient orders;

    @Test
    void onlyOwnerCanAcceptAndTheCreatedOrderSurvivesRefreshAndRetry() throws Exception {
        long request = createRequest();
        long proposal = createProposal(request);
        stubPharmacist(OWNER, 11L);
        stubPharmacist(OTHER, 12L);

        mvc.perform(put(ACCEPT, request, proposal).contentType(MediaType.APPLICATION_JSON).content(TERMS))
                .andExpect(status().isUnauthorized());
        accept(request, proposal, OTHER, TERMS).andExpect(status().isNotFound());
        accept(request, proposal, OWNER, TERMS.replace("8.7525", "9.00")).andExpect(status().isConflict());
        verifyNoInteractions(supplier, orders);

        stubOffer();
        when(orders.create(eq(request), any())).thenReturn(new OrderReference(71L));
        accept(request, proposal, OWNER, TERMS)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.commandeId").value(71))
                .andExpect(jsonPath("$.propositionRetenueId").value(proposal))
                .andExpect(jsonPath("$.statut").value("OUVERTE"));
        accept(request, proposal, OWNER, TERMS).andExpect(jsonPath("$.commandeId").value(71));
        mvc.perform(get("/api/emergencies/{id}", request))
                .andExpect(status().isOk()).andExpect(jsonPath("$.commandeId").value(71));
        mvc.perform(delete("/api/emergencies/{id}/proposals/{proposalId}", request, proposal))
                .andExpect(status().isConflict());
        verify(orders).create(request, new OrderRequest(proposal, 11L, 42L, 20, new BigDecimal("8.7525")));
    }

    @Test
    void retriesTheSameFrozenProposalAfterAnUnconfirmedOrderResponse() throws Exception {
        long request = createRequest();
        long proposal = createProposal(request);
        long alternative = createProposal(request);
        stubPharmacist(OWNER, 11L);
        stubOffer();
        FeignException timeout = mock(FeignException.class);
        when(timeout.status()).thenReturn(503);
        when(orders.create(eq(request), any())).thenThrow(timeout).thenReturn(new OrderReference(72L));

        accept(request, proposal, OWNER, TERMS).andExpect(status().isServiceUnavailable());
        mvc.perform(get("/api/emergencies/{id}", request))
                .andExpect(jsonPath("$.propositionRetenueId").value(proposal));
        accept(request, alternative, OWNER, TERMS).andExpect(status().isConflict());
        accept(request, proposal, OWNER, TERMS).andExpect(jsonPath("$.commandeId").value(72));
        verify(supplier).findAvailableOffers(7L, 20);
        verify(orders, times(2)).create(request, new OrderRequest(proposal, 11L, 42L, 20, new BigDecimal("8.7525")));
    }

    private void stubPharmacist(String cookie, long userId) {
        when(users.pharmacist(cookie)).thenReturn(new Pharmacist(userId));
    }

    private void stubOffer() {
        when(supplier.findAvailableOffers(7L, 20)).thenReturn(List.of(
                new OffreDisponibleResponse(41L, 22L, 24, new BigDecimal("8.75")),
                new OffreDisponibleResponse(42L, 22L, 26, new BigDecimal("8.7525"))));
    }

    private org.springframework.test.web.servlet.ResultActions accept(long request, long proposal, String cookie,
            String terms) throws Exception {
        return mvc.perform(put(ACCEPT, request, proposal).header(HttpHeaders.COOKIE, cookie)
                .contentType(MediaType.APPLICATION_JSON).content(terms));
    }

    private long createRequest() throws Exception {
        String body = mvc.perform(post("/api/emergencies").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"medicamentId":7,"pharmacienUserId":11,"quantite":20}
                                """))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private long createProposal(long request) throws Exception {
        String body = mvc.perform(post("/api/emergencies/{id}/proposals", request).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fournisseurUserId":22,"quantiteProposee":20,"prixUnitaire":8.7525}
                                """))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }
}

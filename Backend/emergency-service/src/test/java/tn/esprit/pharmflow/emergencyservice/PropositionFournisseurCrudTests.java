package tn.esprit.pharmflow.emergencyservice;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import tn.esprit.pharmflow.emergencyservice.repository.PropositionFournisseurRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "emergency.messaging.publish-enabled=false",
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "spring.datasource.url=jdbc:h2:mem:proposal-crud",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
class PropositionFournisseurCrudTests {

    private static final String UPDATE = """
            {"quantiteProposee":14,"prixUnitaire":19.875}
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PropositionFournisseurRepository repository;

    @Test
    void createsTwoProposalsAndPersistsUpdatesAndDeletion() throws Exception {
        long requestId = createRequest();
        long firstId = createProposal(requestId, 42);
        long secondId = createProposal(requestId, 43);

        mockMvc.perform(get("/api/emergencies/{id}/proposals", requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value((int) firstId))
                .andExpect(jsonPath("$[1].id").value((int) secondId));

        mockMvc.perform(get("/api/emergencies/proposals").param("fournisseurUserId", "43"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + firstId + ")]").isEmpty())
                .andExpect(jsonPath("$[?(@.id == " + secondId + ")]").isNotEmpty());

        mockMvc.perform(get("/api/emergencies").param("pharmacienUserId", "8"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + requestId + ")]").isNotEmpty());
        mockMvc.perform(get("/api/emergencies").param("pharmacienUserId", "99999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(put("/api/emergencies/{id}/proposals/{proposalId}", requestId, firstId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(UPDATE))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/emergencies/{id}/proposals/{proposalId}", requestId, firstId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantiteProposee").value(14))
                .andExpect(jsonPath("$.prixUnitaire").value(19.875))
                .andExpect(jsonPath("$.fournisseurUserId").value(42))
                .andExpect(jsonPath("$.statut").value("SOUMISE"));

        mockMvc.perform(delete("/api/emergencies/{id}/proposals/{proposalId}", requestId, firstId))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/emergencies/{id}/proposals/{proposalId}", requestId, firstId))
                .andExpect(status().isNotFound());
        assertThat(repository.existsById(secondId)).isTrue();
    }

    @Test
    void rejectsReadingOrChangingAProposalThroughAnotherRequest() throws Exception {
        long requestId = createRequest();
        long otherId = createRequest();
        long proposalId = createProposal(requestId, 42);

        mockMvc.perform(get("/api/emergencies/{id}/proposals/{proposalId}", otherId, proposalId))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/emergencies/{id}/proposals/{proposalId}", otherId, proposalId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(UPDATE))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/emergencies/{id}/proposals/{proposalId}", otherId, proposalId))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/emergencies/{id}/proposals/{proposalId}", requestId, proposalId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.quantiteProposee").value(10));
    }

    @Test
    void rejectsInvalidPriceAndReturnsNotFoundForMissingParent() throws Exception {
        long requestId = createRequest();

        mockMvc.perform(post("/api/emergencies/{id}/proposals", requestId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fournisseurUserId":42,"quantiteProposee":10,"prixUnitaire":1.23456}
                                """))
                .andExpect(status().isBadRequest());

        mockMvc.perform(get("/api/emergencies/{id}/proposals", requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
        mockMvc.perform(get("/api/emergencies/{id}/proposals", Long.MAX_VALUE))
                .andExpect(status().isNotFound());
    }

    @Test
    void deletesAssociatedProposalsWhenTheirRequestIsDeleted() throws Exception {
        long requestId = createRequest();
        long proposalId = createProposal(requestId, 42);

        mockMvc.perform(delete("/api/emergencies/{id}", requestId))
                .andExpect(status().isNoContent());

        assertThat(repository.existsById(proposalId)).isFalse();
    }

    private long createRequest() throws Exception {
        MvcResult response = mockMvc.perform(post("/api/emergencies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"medicamentId":12,"pharmacienUserId":8,"quantite":20}
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        return readId(response);
    }

    private long createProposal(long requestId, long supplierId) throws Exception {
        MvcResult response = mockMvc.perform(post("/api/emergencies/{id}/proposals", requestId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fournisseurUserId":%d,"quantiteProposee":10,"prixUnitaire":12.5}
                                """.formatted(supplierId)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.demandeUrgenteId").value((int) requestId))
                .andExpect(jsonPath("$.statut").value("SOUMISE"))
                .andReturn();
        long proposalId = readId(response);
        assertThat(response.getResponse().getHeader("Location"))
                .isEqualTo("/api/emergencies/" + requestId + "/proposals/" + proposalId);
        return proposalId;
    }

    private long readId(MvcResult response) throws Exception {
        Number id = JsonPath.read(response.getResponse().getContentAsString(), "$.id");
        return id.longValue();
    }
}

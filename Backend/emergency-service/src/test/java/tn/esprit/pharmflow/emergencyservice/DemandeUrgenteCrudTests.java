package tn.esprit.pharmflow.emergencyservice;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;

import tn.esprit.pharmflow.emergencyservice.entity.DemandeUrgente;
import tn.esprit.pharmflow.emergencyservice.messaging.UrgenceOuverteOutboxRepository;
import tn.esprit.pharmflow.emergencyservice.repository.DemandeUrgenteRepository;
import tn.esprit.pharmflow.emergencyservice.repository.PropositionFournisseurRepository;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "emergency.messaging.publish-enabled=false",
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "spring.autoconfigure.exclude=org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration"
})
@AutoConfigureMockMvc
class DemandeUrgenteCrudTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PlatformTransactionManager transactionManager;

    @MockitoBean
    private DemandeUrgenteRepository repository;

    @MockitoBean
    private PropositionFournisseurRepository propositionRepository;

    @MockitoBean
    private UrgenceOuverteOutboxRepository outbox;

    @Test
    void listsRequestsAndReturnsAnEmptyArrayWhenNoneRemain() throws Exception {
        when(repository.findAll(Sort.by("id"))).thenReturn(List.of(openRequest())).thenReturn(List.of());

        mockMvc.perform(get("/api/emergencies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].statut").value("OUVERTE"));

        mockMvc.perform(get("/api/emergencies"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void updatesMedicationAndQuantityWhilePreservingTheOtherFields() throws Exception {
        when(repository.findByIdForUpdate(1L)).thenReturn(Optional.of(openRequest()));

        mockMvc.perform(put("/api/emergencies/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"medicamentId":22,"quantite":30}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.medicamentId").value(22))
                .andExpect(jsonPath("$.pharmacienUserId").value(8))
                .andExpect(jsonPath("$.quantite").value(30))
                .andExpect(jsonPath("$.statut").value("OUVERTE"))
                .andExpect(jsonPath("$.dateCreation").value("2026-11-30T10:00:00Z"));
    }

    @Test
    void rejectsInvalidUpdatesBeforeLookingUpTheRequest() throws Exception {
        mockMvc.perform(put("/api/emergencies/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"medicamentId":22,"quantite":0}
                                """))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(repository);
    }

    @Test
    void returnsNotFoundForUpdateOrDeleteOfAMissingRequest() throws Exception {
        when(repository.findByIdForUpdate(1L)).thenReturn(Optional.empty());

        mockMvc.perform(put("/api/emergencies/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"medicamentId":22,"quantite":30}
                                """))
                .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/emergencies/1"))
                .andExpect(status().isNotFound());
    }

    @Test
    void deletesAnOpenRequest() throws Exception {
        DemandeUrgente demande = openRequest();
        when(repository.findByIdForUpdate(1L)).thenReturn(Optional.of(demande));

        mockMvc.perform(delete("/api/emergencies/1"))
                .andExpect(status().isNoContent());

        verify(repository).delete(demande);
    }

    private DemandeUrgente openRequest() {
        DemandeUrgente demande = new DemandeUrgente(12L, 8L, 10);
        ReflectionTestUtils.setField(demande, "id", 1L);
        ReflectionTestUtils.setField(demande, "dateCreation", Instant.parse("2026-11-30T10:00:00Z"));
        return demande;
    }
}

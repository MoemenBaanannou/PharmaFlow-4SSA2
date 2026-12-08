package tn.esprit.pharmflow.emergencyservice;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;

import tn.esprit.pharmflow.emergencyservice.messaging.UrgenceOuverteOutboxRepository;
import tn.esprit.pharmflow.emergencyservice.repository.DemandeUrgenteRepository;
import tn.esprit.pharmflow.emergencyservice.repository.PropositionFournisseurRepository;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "emergency.messaging.publish-enabled=false",
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "spring.autoconfigure.exclude=org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration"
})
@AutoConfigureMockMvc
class EmergencyOpenApiTests {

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
    void documentsEmergencyEndpointsAndTheirResponseCodes() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.servers[0].url").value("/"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("PharmFlow Emergency API"))
                .andExpect(jsonPath("$.paths['/api/emergencies'].post.responses['201']").exists())
                .andExpect(jsonPath("$.paths['/api/emergencies'].post.responses['400']").exists())
                .andExpect(jsonPath("$.paths['/api/emergencies/{id}'].get.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/emergencies/{id}'].get.responses['404']").exists())
                .andExpect(jsonPath("$.paths['/api/emergencies/{id}/offers'].get.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/emergencies'].get.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/emergencies/{id}'].put.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/emergencies/{id}'].delete.responses['204']").exists())
                .andExpect(jsonPath("$.paths['/api/emergencies/{id}/proposals'].post.responses['201']").exists())
                .andExpect(jsonPath("$.paths['/api/emergencies/{id}/proposals'].get.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/emergencies/{id}/proposals/{proposalId}'].get.responses['404']").exists())
                .andExpect(jsonPath("$.paths['/api/emergencies/{id}/proposals/{proposalId}'].put.responses['200']").exists())
                .andExpect(jsonPath("$.paths['/api/emergencies/{id}/proposals/{proposalId}'].delete.responses['204']").exists());
    }

    @Test
    void servesSwaggerUi() throws Exception {
        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Swagger UI")));
    }
}

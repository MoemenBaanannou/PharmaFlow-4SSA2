package tn.pharmaflow.supplier_service.controller;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.json.JsonCompareMode;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static tn.pharmaflow.supplier_service.security.IdentitesTest.administrateur;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class ActuatorEndpointsTests {
    @Autowired private MockMvc mvc;

    @Test
    void laSanteEstReellementUpAvecMySqlSansDetails() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk())
                .andExpect(content().json("{\"status\":\"UP\"}", JsonCompareMode.STRICT))
                .andExpect(jsonPath("$.components").doesNotExist())
                .andExpect(jsonPath("$.details").doesNotExist());
    }

    @Test
    void infoExposeUniquementDesInformationsPubliques() throws Exception {
        mvc.perform(get("/actuator/info").with(administrateur())).andExpect(status().isOk())
                .andExpect(content().json("{\"application\":{\"nom\":\"supplier-service\",\"contratInventory\":\"provisoire\"}}", JsonCompareMode.STRICT))
                .andExpect(jsonPath("$.env").doesNotExist()).andExpect(jsonPath("$.git").doesNotExist())
                .andExpect(jsonPath("$.java").doesNotExist()).andExpect(jsonPath("$.build").doesNotExist());
    }

    @Test
    void lesEndpointsSensiblesEtLesEcrituresNeSontPasExposes() throws Exception {
        for (String nom : List.of("env", "configprops", "beans", "heapdump", "loggers", "mappings", "scheduledtasks")) {
            mvc.perform(get("/actuator/" + nom).with(administrateur())).andExpect(status().isNotFound());
        }
        mvc.perform(post("/actuator/health").with(administrateur())).andExpect(status().isMethodNotAllowed());
    }
}

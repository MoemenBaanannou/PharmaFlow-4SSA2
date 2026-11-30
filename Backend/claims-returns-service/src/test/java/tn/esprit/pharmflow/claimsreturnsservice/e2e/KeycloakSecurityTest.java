package tn.esprit.pharmflow.claimsreturnsservice.e2e;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** With claims.security.enabled=true the API requires a Keycloak JWT; X-User-* headers are ignored. */
@SpringBootTest(properties = "claims.security.enabled=true")
@AutoConfigureMockMvc
@ActiveProfiles({"local", "test"})
class KeycloakSecurityTest {

    @Autowired
    MockMvc mvc;

    @Test
    void withoutToken_isUnauthorized() throws Exception {
        mvc.perform(get("/api/claims").header("X-User-Role", "ADMIN"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void healthStaysPublic() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }
}

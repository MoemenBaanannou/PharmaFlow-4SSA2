package tn.pharmaflow.supplier_service.exception;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class GlobalExceptionHandlerTests {
    private MockMvc mvc;

    @BeforeEach
    void configurerMvc() {
        Clock horloge = Clock.fixed(Instant.parse("2026-11-30T12:00:00Z"), ZoneOffset.UTC);
        mvc = MockMvcBuilders.standaloneSetup(new ControleurTest())
                .setControllerAdvice(new GlobalExceptionHandler(horloge)).build();
    }

    @Test
    void masqueLesDetailsTechniquesDansLeJson500() throws Exception {
        mvc.perform(get("/__tests/technique")).andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500)).andExpect(jsonPath("$.error").value("Internal Server Error"))
                .andExpect(jsonPath("$.message").value("Une erreur technique interne est survenue."))
                .andExpect(jsonPath("$.path").value("/__tests/technique"))
                .andExpect(jsonPath("$.timestamp").exists()).andExpect(jsonPath("$.trace").doesNotExist())
                .andExpect(jsonPath("$.exception").doesNotExist());
    }

    @Test
    void traduitUnConflitOptimisteEn409() throws Exception {
        mvc.perform(get("/__tests/conflit")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409)).andExpect(jsonPath("$.path").value("/__tests/conflit"));
    }

    @RestController
    @TestComponent
    static class ControleurTest {
        @GetMapping("/__tests/technique")
        public String erreurTechnique() {
            throw new IllegalStateException("Information technique confidentielle a ne pas retourner");
        }

        @GetMapping("/__tests/conflit")
        public String conflit() {
            throw new ConflitConcurrenceException();
        }
    }
}

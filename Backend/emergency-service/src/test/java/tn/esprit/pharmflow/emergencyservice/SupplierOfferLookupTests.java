package tn.esprit.pharmflow.emergencyservice;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "emergency.messaging.publish-enabled=false",
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "spring.datasource.url=jdbc:h2:mem:supplier-lookup",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
class SupplierOfferLookupTests {

    private static final AtomicReference<String> supplierQuery = new AtomicReference<>();
    private static HttpServer supplier;

    @Autowired
    private MockMvc mockMvc;

    @DynamicPropertySource
    static void configureSupplierUrl(DynamicPropertyRegistry registry) throws IOException {
        supplier = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        supplier.createContext("/api/suppliers/offers", SupplierOfferLookupTests::answerOfferLookup);
        supplier.start();

        registry.add("spring.cloud.openfeign.client.config.supplier-service.url",
                () -> "http://127.0.0.1:" + supplier.getAddress().getPort());
    }

    @AfterAll
    static void stopSupplier() {
        if (supplier != null) {
            supplier.stop(0);
        }
    }

    @Test
    void sendsTheStoredMedicationAndQuantityAndReturnsOnlyTheOfferFields() throws Exception {
        String requestId = createEmergency(2, 12);

        mockMvc.perform(get("/api/emergencies/{id}/offers", requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].offreId").value(13))
                .andExpect(jsonPath("$[0].fournisseurUserId").value(3))
                .andExpect(jsonPath("$[0].quantiteDisponible").value(20))
                .andExpect(jsonPath("$[0].prixUnitaire").value(8.75))
                .andExpect(jsonPath("$[0].nomMedicament").doesNotExist());

        assertThat(supplierQuery.get().split("&")).containsExactlyInAnyOrder("medicamentId=2", "quantite=12");
    }

    @Test
    void returnsAnEmptyListWhenSupplierHasNoOffers() throws Exception {
        String requestId = createEmergency(3, 12);

        mockMvc.perform(get("/api/emergencies/{id}/offers", requestId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void returnsNotFoundWithoutCallingSupplierWhenTheRequestIsMissing() throws Exception {
        supplierQuery.set(null);

        mockMvc.perform(get("/api/emergencies/{id}/offers", Long.MAX_VALUE))
                .andExpect(status().isNotFound());

        assertThat(supplierQuery.get()).isNull();
    }

    @Test
    void returnsServiceUnavailableWhenSupplierIsUnavailable() throws Exception {
        String requestId = createEmergency(4, 12);

        mockMvc.perform(get("/api/emergencies/{id}/offers", requestId))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void rejectsAnInvalidSupplierResponse() throws Exception {
        String requestId = createEmergency(5, 12);

        mockMvc.perform(get("/api/emergencies/{id}/offers", requestId))
                .andExpect(status().isBadGateway());
    }

    private String createEmergency(long medicamentId, int quantite) throws Exception {
        String location = mockMvc.perform(post("/api/emergencies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"medicamentId":%d,"pharmacienUserId":1,"quantite":%d}
                                """.formatted(medicamentId, quantite)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("Location");
        return location.substring(location.lastIndexOf('/') + 1);
    }

    private static void answerOfferLookup(HttpExchange exchange) throws IOException {
        try (exchange) {
            String query = exchange.getRequestURI().getRawQuery();
            supplierQuery.set(query);
            List<String> parameters = query == null ? List.of() : Arrays.asList(query.split("&"));
            int status = 200;
            String body = "[]";

            if (!"GET".equals(exchange.getRequestMethod()) || !parameters.contains("quantite=12")) {
                status = 400;
            } else if (parameters.contains("medicamentId=2")) {
                body = """
                        [{"offreId":13,"fournisseurUserId":3,"quantiteDisponible":20,
                          "prixUnitaire":8.75,"nomMedicament":"Sample medication"}]
                        """;
            } else if (parameters.contains("medicamentId=4")) {
                status = 503;
            } else if (parameters.contains("medicamentId=5")) {
                body = "{invalid";
            }
            byte[] response = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(status, response.length);
            exchange.getResponseBody().write(response);
        }
    }
}

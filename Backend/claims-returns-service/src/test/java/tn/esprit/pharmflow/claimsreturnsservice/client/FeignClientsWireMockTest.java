package tn.esprit.pharmflow.claimsreturnsservice.client;

import com.github.tomakehurst.wiremock.WireMockServer;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tn.esprit.pharmflow.claimsreturnsservice.client.dto.CommandeDto;
import tn.esprit.pharmflow.claimsreturnsservice.client.dto.CommandeRemplacementRequest;
import tn.esprit.pharmflow.claimsreturnsservice.client.dto.CommandeRemplacementRequest.LigneRemplacement;
import tn.esprit.pharmflow.claimsreturnsservice.exception.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Real HTTP calls through the Feign clients + Resilience4j, against a WireMock server.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.cloud.openfeign.client.config.order-service.read-timeout=500",
        "resilience4j.circuitbreaker.instances.order-service.sliding-window-size=4",
        "resilience4j.circuitbreaker.instances.order-service.minimum-number-of-calls=4"
})
@ActiveProfiles({"local", "test"})
class FeignClientsWireMockTest {

    static final UUID COMMANDE = UUID.fromString("11111111-1111-1111-1111-111111111111");
    static final UUID LIGNE = UUID.fromString("22222222-2222-2222-2222-222222222222");
    static final UUID RECLAMATION = UUID.fromString("33333333-3333-3333-3333-333333333333");
    static final String URL_COMMANDE = "/api/orders/" + COMMANDE;

    static final WireMockServer wireMock = new WireMockServer(wireMockConfig().dynamicPort());

    static {
        wireMock.start();
    }

    @DynamicPropertySource
    static void clientUrls(DynamicPropertyRegistry registry) {
        for (String client : List.of("order", "delivery", "inventory", "supplier")) {
            registry.add("clients." + client + ".url", wireMock::baseUrl);
        }
    }

    @Autowired
    OrderGateway orderGateway;
    @Autowired
    InventoryGateway inventoryGateway;
    @Autowired
    SupplierGateway supplierGateway;
    @Autowired
    CircuitBreakerRegistry circuitBreakerRegistry;

    @BeforeEach
    void reset() {
        wireMock.resetAll();
        circuitBreakerRegistry.getAllCircuitBreakers().forEach(CircuitBreaker::reset);
    }

    @AfterEach
    void clearRequestContext() {
        RequestContextHolder.resetRequestAttributes();
    }

    @AfterAll
    static void stop() {
        wireMock.stop();
    }

    @Test
    void ok200_isDeserialized() {
        wireMock.stubFor(get(URL_COMMANDE).willReturn(okJson("""
                {"id":"%s","pharmacieIdExterne":"aaaaaaaa-0000-0000-0000-000000000001",
                 "fournisseurIdExterne":"bbbbbbbb-0000-0000-0000-000000000001","statut":"LIVREE",
                 "lignes":[{"id":"%s","medicamentIdExterne":"cccccccc-0000-0000-0000-000000000001",
                            "designationSnapshot":"Doliprane 1000mg","quantiteCommandee":50,"prixUnitaireConvenu":2.5}]}
                """.formatted(COMMANDE, LIGNE))));

        CommandeDto commande = orderGateway.getCommande(COMMANDE);

        assertThat(commande.pharmacieIdExterne()).isEqualTo(UUID.fromString("aaaaaaaa-0000-0000-0000-000000000001"));
        assertThat(commande.ligne(LIGNE)).get()
                .satisfies(l -> assertThat(l.prixUnitaireConvenu()).isEqualByComparingTo(new BigDecimal("2.5")));
    }

    @Test
    void supplierStatus_isMappedToActive() {
        UUID fournisseur = UUID.randomUUID();
        wireMock.stubFor(get("/api/suppliers/" + fournisseur + "/verification")
                .willReturn(okJson("{\"id\":\"" + fournisseur + "\",\"nom\":\"MedSupply\",\"statut\":\"ACTIF\"}")));

        assertThat(supplierGateway.verifierFournisseur(fournisseur).estActif()).isTrue();
    }

    @Test
    void notFound404_becomesSpecificException_andIsNotRetried() {
        wireMock.stubFor(get(URL_COMMANDE).willReturn(notFound()));

        assertThatThrownBy(() -> orderGateway.getCommande(COMMANDE)).isInstanceOf(CommandeIntrouvableException.class);
        wireMock.verify(1, getRequestedFor(urlEqualTo(URL_COMMANDE)));
    }

    @Test
    void notFound404_onInventory_becomesLotIntrouvable() {
        wireMock.stubFor(get("/api/inventory/lots/XX").willReturn(notFound()));

        assertThatThrownBy(() -> inventoryGateway.getLot("XX")).isInstanceOf(LotIntrouvableException.class);
    }

    @Test
    void error500_isRetriedThenBecomes503() {
        wireMock.stubFor(get(URL_COMMANDE).willReturn(serverError()));

        assertThatThrownBy(() -> orderGateway.getCommande(COMMANDE))
                .isInstanceOf(ServiceIndisponibleException.class)
                .hasMessageContaining("order-service unavailable");
        wireMock.verify(3, getRequestedFor(urlEqualTo(URL_COMMANDE)));
    }

    @Test
    void timeout_becomes503() {
        wireMock.stubFor(get(URL_COMMANDE).willReturn(okJson("{}").withFixedDelay(1500)));

        assertThatThrownBy(() -> orderGateway.getCommande(COMMANDE)).isInstanceOf(ServiceIndisponibleException.class);
    }

    @Test
    void repeatedFailures_openTheCircuit_andCallsFailFastWithoutHttp() {
        wireMock.stubFor(get(URL_COMMANDE).willReturn(serverError()));

        assertThatThrownBy(() -> orderGateway.getCommande(COMMANDE)).isInstanceOf(ServiceIndisponibleException.class);
        assertThatThrownBy(() -> orderGateway.getCommande(COMMANDE)).isInstanceOf(ServiceIndisponibleException.class);
        assertThat(circuitBreakerRegistry.circuitBreaker("order-service").getState())
                .isEqualTo(CircuitBreaker.State.OPEN);
        int requestsSoFar = wireMock.findAll(getRequestedFor(urlEqualTo(URL_COMMANDE))).size();

        assertThatThrownBy(() -> orderGateway.getCommande(COMMANDE)).isInstanceOf(CircuitOuvertException.class);
        wireMock.verify(requestsSoFar, getRequestedFor(urlEqualTo(URL_COMMANDE)));
    }

    @Test
    void callerJwt_isForwarded() {
        MockHttpServletRequest incoming = new MockHttpServletRequest();
        incoming.addHeader("Authorization", "Bearer test-token-123");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(incoming));
        wireMock.stubFor(get(URL_COMMANDE).willReturn(okJson("{\"id\":\"" + COMMANDE + "\"}")));

        orderGateway.getCommande(COMMANDE);

        wireMock.verify(getRequestedFor(urlEqualTo(URL_COMMANDE))
                .withHeader("Authorization", equalTo("Bearer test-token-123")));
    }

    @Test
    void replacement201_returnsCreatedOrder() {
        UUID nouvelleCommande = UUID.randomUUID();
        wireMock.stubFor(post("/api/orders/replacement")
                .withRequestBody(matchingJsonPath("$.reclamationId", equalTo(RECLAMATION.toString())))
                .willReturn(aResponse().withStatus(201).withHeader("Content-Type", "application/json")
                        .withBody("{\"commandeId\":\"" + nouvelleCommande + "\",\"statut\":\"CREEE\"}")));

        var resultat = orderGateway.creerCommandeRemplacement(remplacementRequest());

        assertThat(resultat.estCree()).isTrue();
        assertThat(resultat.commandeId()).isEqualTo(nouvelleCommande);
    }

    @Test
    void replacement409_isPassedThroughAsConflict() {
        wireMock.stubFor(post("/api/orders/replacement").willReturn(aResponse().withStatus(409)));

        assertThatThrownBy(() -> orderGateway.creerCommandeRemplacement(remplacementRequest()))
                .isInstanceOf(ConflitDistantException.class);
    }

    @Test
    void replacement500_fallsBackToPending_withoutRetry() {
        wireMock.stubFor(post("/api/orders/replacement").willReturn(serverError()));

        var resultat = orderGateway.creerCommandeRemplacement(remplacementRequest());

        assertThat(resultat.estCree()).isFalse();
        assertThat(resultat.erreur()).contains("order-service unavailable");
        wireMock.verify(1, postRequestedFor(urlEqualTo("/api/orders/replacement")));
    }

    private CommandeRemplacementRequest remplacementRequest() {
        return new CommandeRemplacementRequest(RECLAMATION, UUID.randomUUID(), UUID.randomUUID(),
                List.of(new LigneRemplacement(UUID.randomUUID(), 2)));
    }
}

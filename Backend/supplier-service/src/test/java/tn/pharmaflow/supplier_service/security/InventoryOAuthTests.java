package tn.pharmaflow.supplier_service.security;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import com.sun.net.httpserver.HttpServer;
import feign.RequestTemplate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import tn.pharmaflow.supplier_service.exception.InventoryException;
import static org.junit.jupiter.api.Assertions.*;

class InventoryOAuthTests {
    private HttpServer serveur;
    private String url;
    private final AtomicInteger appels = new AtomicInteger();
    private final AtomicInteger statut = new AtomicInteger(200);
    private final AtomicReference<String> corps = new AtomicReference<>();
    private final AtomicReference<String> authorization = new AtomicReference<>();
    @BeforeEach void preparer() throws Exception {
        serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        url = "http://127.0.0.1:" + serveur.getAddress().getPort() + "/token";
        serveur.createContext("/token", requete -> {
            appels.incrementAndGet();
            corps.set(new String(requete.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            authorization.set(requete.getRequestHeaders().getFirst("Authorization"));
            byte[] resultat = (statut.get() == 200
                    ? "{\"access_token\":\"jeton-technique-simule\",\"token_type\":\"Bearer\",\"expires_in\":3600}"
                    : "{\"error\":\"invalid_client\",\"error_description\":\"secret-fictif-ne-pas-exposer\"}").getBytes(StandardCharsets.UTF_8);
            requete.getResponseHeaders().set("Content-Type", "application/json");
            requete.sendResponseHeaders(statut.get(), resultat.length);
            try (var sortie = requete.getResponseBody()) { sortie.write(resultat); }
        });
        serveur.start();
    }
    @AfterEach void arreter() { serveur.stop(0); SecurityContextHolder.clearContext(); }
    private InventoryOAuthProperties proprietes() {
        return new InventoryOAuthProperties(true, url, "supplier-test-client", "secret-fictif-test", List.of("inventory.medicaments.read"));
    }
    @Test void clientCredentialsObtientEtReutiliseUnTokenTechniqueSansRelayerCeluiDeLutilisateur() {
        var manager = new InventoryOAuthConfig().inventoryAuthorizedClientManager(proprietes(), new MockEnvironment());
        var interceptor = new InventoryBearerInterceptor(manager);
        var utilisateur = Jwt.withTokenValue("jwt-utilisateur-a-ne-pas-relayer").header("alg", "RS256").subject("humain").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(utilisateur));
        for (int i = 0; i < 2; i++) {
            var requete = new RequestTemplate(); requete.header("Authorization", "Bearer autre-token-a-retirer");
            interceptor.apply(requete);
            assertEquals(List.of("Bearer jeton-technique-simule"), List.copyOf(requete.headers().get("Authorization")));
        }
        assertEquals(1, appels.get());
        assertTrue(corps.get().contains("grant_type=client_credentials"));
        assertTrue(corps.get().contains("inventory.medicaments.read"));
        assertTrue(authorization.get().startsWith("Basic "));
        assertFalse(corps.get().contains("jwt-utilisateur"));
    }
    @Test void echecAuthentificationTechniqueProduit503SansSecretNiEnvoiAnonyme() {
        statut.set(401);
        var manager = new InventoryOAuthConfig().inventoryAuthorizedClientManager(proprietes(), new MockEnvironment());
        var requete = new RequestTemplate();
        var erreur = assertThrows(InventoryException.class, () -> new InventoryBearerInterceptor(manager).apply(requete));
        assertEquals(503, erreur.getStatutHttp()); assertEquals(1, appels.get());
        assertFalse(erreur.getMessage().contains("secret-fictif")); assertNull(erreur.getCause());
        assertFalse(requete.headers().containsKey("Authorization"));
    }
    @Test void productionExigeHttpsEtProprietesNeDivulguentPasLeSecret() {
        var environnement = new MockEnvironment(); environnement.setActiveProfiles("prod");
        assertThrows(IllegalStateException.class, () -> new InventoryOAuthConfig().inventoryAuthorizedClientManager(proprietes(), environnement));
        assertFalse(proprietes().toString().contains("secret-fictif"));
        assertFalse(new InventoryOAuthProperties(true, "", "", "", List.of()).isConfigurationValide());
    }
}

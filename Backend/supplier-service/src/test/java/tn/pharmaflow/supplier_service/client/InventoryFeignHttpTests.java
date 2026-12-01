package tn.pharmaflow.supplier_service.client;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import com.sun.net.httpserver.HttpServer;
import feign.Request;
import feign.Retryer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.openfeign.FeignClientBuilder;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;
import tn.pharmaflow.supplier_service.config.InventoryProperties;
import tn.pharmaflow.supplier_service.exception.InventoryException;
import tn.pharmaflow.supplier_service.service.InventoryVerificationService;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("dev")
class InventoryFeignHttpTests {
    @Autowired private ApplicationContext contexte;

    private HttpServer serveur;
    private ExecutorService executants;
    private InventoryVerificationService verification;
    private InventoryClient client;
    private String url;
    private boolean actif;
    private final UUID id = UUID.randomUUID();
    private final AtomicInteger appels = new AtomicInteger();
    private final AtomicReference<Scenario> scenario = new AtomicReference<>();
    private final AtomicReference<String> chemin = new AtomicReference<>();
    private final AtomicReference<String> accept = new AtomicReference<>();

    private record Scenario(int statut, String corps, int delaiMillis) {
    }

    @BeforeEach
    void demarrerServeurHttpSimule() throws IOException {
        serveur = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        executants = Executors.newCachedThreadPool();
        serveur.setExecutor(executants);
        scenario.set(new Scenario(200, "{\"id\":\"" + id + "\",\"nom\":\"Champ supplementaire\"}", 0));
        serveur.createContext("/", echange -> {
            appels.incrementAndGet();
            chemin.set(echange.getRequestURI().getPath());
            accept.set(echange.getRequestHeaders().getFirst("Accept"));
            Scenario reponse = scenario.get();
            try {
                if (reponse.delaiMillis() > 0) {
                    Thread.sleep(reponse.delaiMillis());
                }
                echange.getResponseHeaders().set("Content-Type", "application/json");
                byte[] corps = reponse.corps().getBytes(java.nio.charset.StandardCharsets.UTF_8);
                echange.sendResponseHeaders(reponse.statut(), reponse.statut() == 204 ? -1 : corps.length);
                if (reponse.statut() != 204) {
                    echange.getResponseBody().write(corps);
                }
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            } catch (IOException exception) {
                // Le client peut fermer sa connexion apres le timeout volontaire.
            } finally {
                echange.close();
            }
        });
        serveur.start();
        actif = true;
        url = "http://localhost:" + serveur.getAddress().getPort();
        client = new FeignClientBuilder(contexte).forType(InventoryClient.class, "inventory")
                .url(url).customize(builder -> builder.options(new Request.Options(
                        300, TimeUnit.MILLISECONDS, 150, TimeUnit.MILLISECONDS, false))
                        .retryer(Retryer.NEVER_RETRY)).build();
        verification = verification(client, url);
    }

    @AfterEach
    void arreterServeur() throws InterruptedException {
        if (actif) {
            serveur.stop(0);
        }
        executants.shutdownNow();
        assertTrue(executants.awaitTermination(5, TimeUnit.SECONDS));
    }

    @Test
    void decodeUnMedicamentEtIgnoreLesChampsNonUtilises() {
        verification.verifierMedicament(id);
        assertEquals("/api/medicaments/" + id, chemin.get());
        assertTrue(accept.get().contains("application/json"));
        assertEquals(1, appels.get());
    }

    @Test
    void traduitUn404MetierValideEn404Supplier() {
        scenario.set(new Scenario(404, "{\"code\":\"MEDICAMENT_INTROUVABLE\",\"id\":\"" + id + "\"}", 0));
        InventoryException erreur = assertThrows(InventoryException.class, () -> verification.verifierMedicament(id));
        assertEquals(404, erreur.getStatutHttp());
        assertEquals(404, erreur.getStatutDistant());
        assertEquals("MEDICAMENT_INTROUVABLE", erreur.getCode());
    }

    @Test
    void neConfondPasUn404DeRouteAvecUnMedicamentAbsent() {
        for (String corps : new String[] {"{\"status\":404,\"error\":\"Not Found\"}", "<html>Not Found</html>",
                "{\"code\":\"MEDICAMENT_INTROUVABLE\",\"id\":\"" + UUID.randomUUID() + "\"}"}) {
            scenario.set(new Scenario(404, corps, 0));
            InventoryException erreur = assertThrows(InventoryException.class, () -> verification.verifierMedicament(id));
            assertEquals(502, erreur.getStatutHttp());
            assertEquals("INVENTORY_CONTRAT_INVALIDE", erreur.getCode());
        }
    }

    @Test
    void distingueRequeteRejeteeAuthentificationEtAcces() {
        int[] statuts = {400, 401, 403};
        String[] codes = {"INVENTORY_REQUETE_REJETEE", "INVENTORY_AUTHENTIFICATION_REFUSEE", "INVENTORY_ACCES_REFUSE"};
        for (int index = 0; index < statuts.length; index++) {
            scenario.set(new Scenario(statuts[index], "{}", 0));
            InventoryException erreur = assertThrows(InventoryException.class, () -> verification.verifierMedicament(id));
            assertEquals(502, erreur.getStatutHttp());
            assertEquals(statuts[index], erreur.getStatutDistant());
            assertEquals(codes[index], erreur.getCode());
        }
        assertEquals(3, appels.get());
    }

    @Test
    void distingueErreursServeurSaturationEtTimeoutHttp() {
        int[] statuts = {500, 503, 504, 429, 408};
        String[] codes = {"INVENTORY_INDISPONIBLE", "INVENTORY_INDISPONIBLE", "INVENTORY_TIMEOUT", "INVENTORY_SATURE", "INVENTORY_TIMEOUT"};
        for (int index = 0; index < statuts.length; index++) {
            scenario.set(new Scenario(statuts[index], "{}", 0));
            InventoryException erreur = assertThrows(InventoryException.class, () -> verification.verifierMedicament(id));
            assertEquals(503, erreur.getStatutHttp());
            assertEquals(statuts[index], erreur.getStatutDistant());
            assertEquals(codes[index], erreur.getCode());
        }
        assertEquals(5, appels.get());
    }

    @Test
    void refuseJsonInvalideIdentifiantAbsentOuDifferentEtReponseVide() {
        for (String corps : new String[] {"{", "{}", "{\"id\":\"" + UUID.randomUUID() + "\"}"}) {
            scenario.set(new Scenario(200, corps, 0));
            InventoryException erreur = assertThrows(InventoryException.class, () -> verification.verifierMedicament(id));
            assertEquals(502, erreur.getStatutHttp());
            assertEquals("INVENTORY_REPONSE_INVALIDE", erreur.getCode());
        }
        scenario.set(new Scenario(204, "", 0));
        assertEquals(502, assertThrows(InventoryException.class, () -> verification.verifierMedicament(id)).getStatutHttp());
    }

    @Test
    void appliqueLeTimeoutSansNouvelleTentativeAutomatique() {
        scenario.set(new Scenario(200, "{\"id\":\"" + id + "\"}", 700));
        InventoryException erreur = assertThrows(InventoryException.class, () -> verification.verifierMedicament(id));
        assertEquals(503, erreur.getStatutHttp());
        assertEquals("INVENTORY_TIMEOUT", erreur.getCode());
        assertEquals(1, appels.get());
    }

    @Test
    void gereUneConnexionRefusee() {
        serveur.stop(0);
        actif = false;
        InventoryException erreur = assertThrows(InventoryException.class, () -> verification.verifierMedicament(id));
        assertEquals(503, erreur.getStatutHttp());
        assertEquals("INVENTORY_INJOIGNABLE", erreur.getCode());
    }

    @Test
    void refuseUneVerificationSansUrlEtSansDiscovery() {
        InventoryVerificationService sansUrl = verification(client, "");
        InventoryException erreur = assertThrows(InventoryException.class, () -> sansUrl.verifierMedicament(id));
        assertEquals("INVENTORY_NON_CONFIGURE", erreur.getCode());
        assertEquals(503, erreur.getStatutHttp());
        assertEquals(0, appels.get());
    }

    private InventoryVerificationService verification(InventoryClient clientFeign, String cible) {
        StaticListableBeanFactory beans = new StaticListableBeanFactory();
        beans.addBean("inventory", clientFeign);
        return new InventoryVerificationService(beans.getBeanProvider(InventoryClient.class),
                new InventoryProperties(cible, false, 300, 150));
    }
}

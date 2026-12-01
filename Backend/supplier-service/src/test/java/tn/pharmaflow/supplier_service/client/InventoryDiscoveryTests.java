package tn.pharmaflow.supplier_service.client;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.cloud.client.DefaultServiceInstance;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.loadbalancer.annotation.LoadBalancerClient;
import org.springframework.cloud.loadbalancer.core.ServiceInstanceListSupplier;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import reactor.core.publisher.Flux;
import tn.pharmaflow.supplier_service.config.InventoryProperties;
import tn.pharmaflow.supplier_service.exception.InventoryException;
import tn.pharmaflow.supplier_service.service.InventoryVerificationService;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {"inventory.service-id=inventory-phase11", "inventory.url=",
        "inventory.discovery-enabled=true", "eureka.client.enabled=false", "spring.cloud.discovery.enabled=true"})
@ActiveProfiles("dev")
@Import(InventoryDiscoveryTests.RegistreSimule.class)
class InventoryDiscoveryTests {
    private static final AtomicReference<List<ServiceInstance>> instances = new AtomicReference<>(List.of());
    @Autowired private ApplicationContext contexte;
    private HttpServer premier;
    private HttpServer second;
    private final AtomicInteger appelsPremier = new AtomicInteger();
    private final AtomicInteger appelsSecond = new AtomicInteger();
    private final AtomicInteger statut = new AtomicInteger(200);
    private InventoryVerificationService verification;

    @TestConfiguration(proxyBeanMethods = false)
    @LoadBalancerClient(name = "inventory-phase11", configuration = ListeInstances.class)
    static class RegistreSimule { }

    @TestConfiguration(proxyBeanMethods = false)
    static class ListeInstances {
        @Bean ServiceInstanceListSupplier instancesInventory() {
            return new ServiceInstanceListSupplier() {
                @Override public String getServiceId() { return "inventory-phase11"; }
                @Override public Flux<List<ServiceInstance>> get() { return Flux.defer(() -> Flux.just(instances.get())); }
            };
        }
    }

    private HttpServer serveur(AtomicInteger compteur) throws Exception {
        HttpServer serveur = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        serveur.createContext("/", requete -> {
            compteur.incrementAndGet();
            String chemin = requete.getRequestURI().getPath();
            String id = chemin.substring(chemin.lastIndexOf('/') + 1);
            byte[] json = ("{\"id\":\"" + id + "\"}").getBytes(StandardCharsets.UTF_8);
            requete.getResponseHeaders().set("Content-Type", "application/json");
            requete.sendResponseHeaders(statut.get(), json.length);
            try (var flux = requete.getResponseBody()) { flux.write(json); }
        });
        serveur.start();
        return serveur;
    }

    @BeforeEach void preparer() throws Exception {
        premier = serveur(appelsPremier);
        second = serveur(appelsSecond);
        instances.set(List.of(new DefaultServiceInstance("a", "inventory-phase11", "localhost", premier.getAddress().getPort(), false),
                new DefaultServiceInstance("b", "inventory-phase11", "localhost", second.getAddress().getPort(), false)));
        // Le nom de bean force le vrai proxy Feign, pas le ClientSimule @Primary des anciens tests.
        InventoryClient client = contexte.getBean(InventoryClient.class.getName(), InventoryClient.class);
        var beans = new StaticListableBeanFactory(java.util.Map.of("client", client));
        verification = new InventoryVerificationService(beans.getBeanProvider(InventoryClient.class),
                new InventoryProperties("", true, 1000, 2000));
    }

    @AfterEach void arreter() {
        instances.set(List.of());
        if (premier != null) premier.stop(0);
        if (second != null) second.stop(0);
    }

    @Test void leVraiLoadBalancerDistribueLesAppelsSurDeuxInstancesHttpSimulees() {
        verification.verifierMedicament(UUID.randomUUID());
        verification.verifierMedicament(UUID.randomUUID());
        assertEquals(1, appelsPremier.get());
        assertEquals(1, appelsSecond.get());
    }

    @Test void aucuneInstanceNeProduitJamaisUnFauxSucces() {
        instances.set(List.of());
        var erreur = assertThrows(InventoryException.class, () -> verification.verifierMedicament(UUID.randomUUID()));
        assertEquals(503, erreur.getStatutHttp());
        assertEquals(0, appelsPremier.get() + appelsSecond.get());
    }

    @Test void uneErreurServeurDistantResteUn503SansRetrySupplementaire() {
        statut.set(503);
        var erreur = assertThrows(InventoryException.class, () -> verification.verifierMedicament(UUID.randomUUID()));
        assertEquals(503, erreur.getStatutHttp());
        assertEquals(1, appelsPremier.get() + appelsSecond.get());
    }
}

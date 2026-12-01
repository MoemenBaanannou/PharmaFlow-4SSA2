package tn.pharmaflow.supplier_service.config;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.junit.jupiter.api.Assertions.*;

class InfrastructureConfigurationTests {
    private HttpServer serveur;
    private final AtomicInteger appels = new AtomicInteger();
    private final ApplicationContextRunner contexte = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withUserConfiguration(EurekaSettingsValidation.class, ConfigClientSettingsValidation.class, ProprietesTest.class);

    @TestConfiguration(proxyBeanMethods = false)
    @EnableConfigurationProperties(InventoryProperties.class)
    static class ProprietesTest { }

    @AfterEach void arreter() { if (serveur != null) serveur.stop(0); }

    private String simulerConfigServer(int statut, String corps) throws Exception {
        serveur = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        serveur.createContext("/", requete -> {
            appels.incrementAndGet();
            byte[] json = corps.getBytes(StandardCharsets.UTF_8);
            requete.getResponseHeaders().set("Content-Type", "application/json");
            requete.sendResponseHeaders(statut, json.length);
            try (var flux = requete.getResponseBody()) { flux.write(json); }
        });
        serveur.start();
        return "http://localhost:" + serveur.getAddress().getPort();
    }

    @Test void developpementAutonomeNeContactePasConfigServerMemeSiUneUrlEstFournie() throws Exception {
        String url = simulerConfigServer(503, "{}");
        contexte.withPropertyValues("spring.profiles.active=dev", "CONFIG_SERVER_URL=" + url).run(application -> {
            assertNull(application.getStartupFailure());
            var env = application.getEnvironment();
            assertEquals("supplier-service", env.getProperty("spring.application.name"));
            assertEquals(8081, env.getProperty("server.port", Integer.class));
            assertFalse(env.getProperty("spring.cloud.config.enabled", Boolean.class));
            assertFalse(env.getProperty("management.health.config.enabled", Boolean.class));
            assertFalse(env.getProperty("eureka.client.enabled", Boolean.class));
            assertFalse(env.getProperty("spring.cloud.service-registry.auto-registration.enabled", Boolean.class));
            assertFalse(env.getProperty("spring.cloud.loadbalancer.retry.enabled", Boolean.class));
            assertEquals(0, appels.get());
        });
    }

    @Test void eurekaActiveSansUrlValideEstUneErreurDeConfiguration() {
        for (String url : new String[]{"", "ftp://eureka:8761/eureka/", "http:///eureka/"}) {
            contexte.withPropertyValues("spring.profiles.active=dev", "eureka.client.enabled=true",
                    "eureka.client.service-url.defaultZone=" + url)
                    .run(application -> assertNotNull(application.getStartupFailure()));
        }
    }

    @Test void adresseEurekaConfigurableEstValideeSansInventerUnServeurDisponible() {
        contexte.withPropertyValues("spring.profiles.active=dev", "eureka.client.enabled=true",
                "eureka.client.service-url.defaultZone=http://eureka-equipe:8761/eureka/")
                .run(application -> {
                    assertNull(application.getStartupFailure());
                    assertTrue(application.containsBean("verifierAdresseEureka"));
                });
    }

    @Test void urlInventoryEtDecouverteSimultaneesSontRefusees() {
        contexte.withPropertyValues("spring.profiles.active=dev", "inventory.url=http://inventory-local:8082",
                "inventory.discovery-enabled=true").run(application -> assertNotNull(application.getStartupFailure()));
    }

    @Test void configClientChargeUneProprieteDepuisUnServeurHttpSimule() throws Exception {
        String corps = "{\"name\":\"supplier-service\",\"profiles\":[\"default\"],\"propertySources\":["
                + "{\"name\":\"simulation-phase11\",\"source\":{\"phase11.marqueur\":\"configuration-simulee\"}}]}";
        String url = simulerConfigServer(200, corps);
        contexte.withPropertyValues("spring.profiles.active=prod,config-client", "CONFIG_SERVER_URL=" + url)
                .run(application -> {
                    assertNull(application.getStartupFailure());
                    assertEquals("configuration-simulee", application.getEnvironment().getProperty("phase11.marqueur"));
                    assertTrue(appels.get() > 0);
                    assertFalse(application.getEnvironment().getProperty("spring.config.import").startsWith("optional:"));
                });
    }

    @Test void configServerObligatoireIndisponibleEmpecheLeChargementEnProduction() throws Exception {
        String url = simulerConfigServer(503, "{}");
        contexte.withPropertyValues("spring.profiles.active=prod,config-client", "CONFIG_SERVER_URL=" + url)
                .run(application -> {
                    assertNotNull(application.getStartupFailure());
                    assertTrue(appels.get() > 0);
                });
    }

    @Test void configServerObligatoireAvecReponseInvalideNeReussitPasFictivement() throws Exception {
        String url = simulerConfigServer(200, "JSON-invalide");
        contexte.withPropertyValues("spring.profiles.active=prod,config-client", "CONFIG_SERVER_URL=" + url)
                .run(application -> assertNotNull(application.getStartupFailure()));
    }

    @Test void profilConfigClientSansUrlNePeutPasDemarrer() {
        contexte.withPropertyValues("spring.profiles.active=prod,config-client", "CONFIG_SERVER_URL=")
                .run(application -> assertNotNull(application.getStartupFailure()));
    }

    @Test void unClientDesactiveNePeutPasMasquerUnProfilConfigObligatoire() throws Exception {
        String url = simulerConfigServer(503, "{}");
        contexte.withPropertyValues("spring.profiles.active=prod,config-client", "CONFIG_SERVER_URL=" + url,
                "spring.cloud.config.enabled=false").run(application -> {
                    assertNotNull(application.getStartupFailure());
                    assertEquals(0, appels.get());
                });
    }

    @Test void unImportOptionnelNePeutPasRemplacerLeContratDuProfilObligatoire() throws Exception {
        String url = simulerConfigServer(200, "{\"name\":\"supplier-service\",\"profiles\":[\"default\"],\"propertySources\":[]}");
        contexte.withPropertyValues("spring.profiles.active=prod,config-client", "CONFIG_SERVER_URL=" + url,
                "spring.config.import=optional:configserver:" + url)
                .run(application -> assertNotNull(application.getStartupFailure()));
    }
}

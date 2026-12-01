package tn.pharmaflow.supplier_service.security;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import static org.junit.jupiter.api.Assertions.*;

class SecurityConfigurationTests {
    @TestConfiguration(proxyBeanMethods = false)
    @EnableConfigurationProperties(SupplierSecurityProperties.class)
    static class Configuration {
        @Bean JwtDecoder decodeur(SupplierSecurityProperties proprietes, Environment environnement) {
            return new SupplierSecurityConfig().supplierJwtDecoder(proprietes, environnement);
        }
    }
    private final ApplicationContextRunner contexte = new ApplicationContextRunner().withUserConfiguration(Configuration.class);

    @Test void issuerJwksEtAudienceSontObligatoiresDansTousLesProfils() {
        for (String profil : List.of("dev", "prod")) {
            for (String champ : List.of("issuer-uri", "jwk-set-uri", "audience")) {
                contexte.withPropertyValues("spring.profiles.active=" + profil, "supplier.security." + champ + "=")
                        .run(application -> assertNotNull(application.getStartupFailure()));
            }
        }
    }
    @Test void productionRefuseLesUrlsSansTls() {
        contexte.withPropertyValues("spring.profiles.active=prod", "supplier.security.issuer-uri=http://keycloak.test/realm")
                .run(application -> assertNotNull(application.getStartupFailure()));
    }
    @Test void configurationHttpsValideNeNecessitePasDeFauxDecodeurNiDeContactAuDemarrage() {
        contexte.withPropertyValues("spring.profiles.active=prod").run(application -> {
            assertNull(application.getStartupFailure());
            assertInstanceOf(SupplierJwtDecoder.class, application.getBean(JwtDecoder.class));
        });
    }
    @Test void urlAvecCredentialsOuProtocoleInvalideEstRefusee() {
        for (String uri : List.of("ftp://keycloak.test", "https://user:secret-fictif@keycloak.test/realm", "http:///realm")) {
            contexte.withPropertyValues("supplier.security.issuer-uri=" + uri)
                    .run(application -> assertNotNull(application.getStartupFailure()));
        }
    }
    @Test void origineCorsWildcardEtRolesHumainsConfondusSontRefuses() {
        contexte.withPropertyValues("supplier.security.cors-allowed-origins=*")
                .run(application -> assertNotNull(application.getStartupFailure()));
        contexte.withPropertyValues("supplier.security.pharmacien-role=FOURNISSEUR")
                .run(application -> assertNotNull(application.getStartupFailure()));
    }
    @Test void rolesClientNeSontPasMelangesAvecCeuxDuRealmOuDunAutreClient() {
        contexte.withPropertyValues("supplier.security.roles-client-id=supplier-role-tests").run(application -> {
            var convertisseur = new KeycloakAuthoritiesConverter(application.getBean(SupplierSecurityProperties.class));
            Jwt jwt = Jwt.withTokenValue("simulation").header("alg", "RS256").subject("sujet")
                    .claim("realm_access", Map.of("roles", List.of("FOURNISSEUR")))
                    .claim("resource_access", Map.of("autre-client", Map.of("roles", List.of("FOURNISSEUR")),
                            "supplier-role-tests", Map.of("roles", List.of("PHARMACIEN")))).build();
            var autorites = convertisseur.convert(jwt).getAuthorities().stream().map(a -> a.getAuthority()).toList();
            assertTrue(autorites.contains("OFFRES_READ")); assertFalse(autorites.contains("OFFRES_WRITE"));
        });
    }
    @Test void compteTechniqueNheritePasDesRolesHumainsEtExigeSesScopes() {
        contexte.run(application -> {
            var convertisseur = new KeycloakAuthoritiesConverter(application.getBean(SupplierSecurityProperties.class));
            var jwt = Jwt.withTokenValue("simulation").header("alg", "RS256").subject("service-account")
                    .claim("azp", "order-tests").claim("realm_access", Map.of("roles", List.of("FOURNISSEUR", "ADMINISTRATEUR")))
                    .claim("scope", "supplier.reservations.read").build();
            var autorites = convertisseur.convert(jwt).getAuthorities().stream().map(a -> a.getAuthority()).toList();
            assertEquals(List.of("RESERVATIONS_READ"), autorites);
        });
    }
}

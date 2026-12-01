package tn.pharmaflow.supplier_service.security;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;

// Identites deja authentifiees SIMULEES : les tests cryptographiques sont separes.
public final class IdentitesTest {
    private IdentitesTest() { }
    private static RequestPostProcessor identite(Map<String, Object> claims, String... permissions) {
        Jwt jwt = Jwt.withTokenValue("identite-simulee-test").header("alg", "RS256")
                .subject("sujet-keycloak-different-du-user-id").issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300)).claims(c -> c.putAll(claims)).build();
        return authentication(new JwtAuthenticationToken(jwt, java.util.Arrays.stream(permissions)
                .map(SimpleGrantedAuthority::new).toList()));
    }
    public static RequestPostProcessor fournisseur(UUID id) {
        return identite(Map.of("fournisseur_user_id", id.toString(), "realm_access", Map.of("roles", List.of("FOURNISSEUR"))),
                "ROLE_FOURNISSEUR", "OFFRES_READ", "OFFRES_WRITE");
    }
    public static RequestPostProcessor order() {
        return identite(Map.of("azp", "order-tests", "scope", "supplier.offres.read supplier.reservations.read supplier.reservations.write"),
                "OFFRES_READ", "RESERVATIONS_READ", "RESERVATIONS_WRITE");
    }
    public static RequestPostProcessor administrateur() {
        return identite(Map.of("realm_access", Map.of("roles", List.of("ADMINISTRATEUR"))), "OFFRES_READ", "MONITORING_READ");
    }
    public static MockHttpServletRequestBuilder lecture(String chemin, Object... variables) {
        return MockMvcRequestBuilders.get(chemin, variables).with(order());
    }
}

package tn.pharmaflow.supplier_service.security;

import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

public final class KeycloakAuthoritiesConverter implements Converter<Jwt, AbstractAuthenticationToken> {
    private final SupplierSecurityProperties proprietes;

    public KeycloakAuthoritiesConverter(SupplierSecurityProperties proprietes) { this.proprietes = proprietes; }

    @Override public AbstractAuthenticationToken convert(Jwt jwt) {
        Set<String> autorites = new HashSet<>();
        Object valeurClient = jwt.getClaims().get("azp");
        String client = valeurClient instanceof String texte ? texte : null;
        boolean order = client != null && proprietes.orderClientIds().contains(client);
        boolean emergency = client != null && proprietes.emergencyClientIds().contains(client);
        boolean monitoring = client != null && proprietes.monitoringClientIds().contains(client);
        if (order || emergency || monitoring) {
            Set<String> scopes = scopes(jwt.getClaims().get("scope"));
            if ((order || emergency) && scopes.contains("supplier.offres.read")) autorites.add("OFFRES_READ");
            if (order && scopes.contains("supplier.reservations.read")) autorites.add("RESERVATIONS_READ");
            if (order && scopes.contains("supplier.reservations.write")) autorites.add("RESERVATIONS_WRITE");
            if (monitoring && scopes.contains("supplier.monitoring.read")) autorites.add("MONITORING_READ");
        } else {
            Object acces = proprietes.rolesClientId().isBlank() ? jwt.getClaims().get("realm_access")
                    : map(jwt.getClaims().get("resource_access")).get(proprietes.rolesClientId());
            Set<String> roles = chaines(map(acces).get("roles"));
            if (roles.contains(proprietes.fournisseurRole())) {
                autorites.add("ROLE_FOURNISSEUR"); autorites.add("OFFRES_WRITE"); autorites.add("OFFRES_READ");
            }
            if (roles.contains(proprietes.pharmacienRole())) autorites.add("OFFRES_READ");
            if (roles.contains(proprietes.administrateurRole())) {
                autorites.add("OFFRES_READ"); autorites.add("MONITORING_READ");
            }
        }
        return new JwtAuthenticationToken(jwt, autorites.stream().map(SimpleGrantedAuthority::new).toList(), jwt.getSubject());
    }

    private Map<?, ?> map(Object objet) { return objet instanceof Map<?, ?> m ? m : Map.of(); }
    private Set<String> chaines(Object objet) {
        Set<String> valeurs = new HashSet<>();
        if (objet instanceof Collection<?> collection) collection.stream().filter(String.class::isInstance)
                .map(String.class::cast).forEach(valeurs::add);
        return valeurs;
    }
    private Set<String> scopes(Object objet) {
        return objet instanceof String texte ? new HashSet<>(java.util.Arrays.asList(texte.split("\\s+"))) : Set.of();
    }
}

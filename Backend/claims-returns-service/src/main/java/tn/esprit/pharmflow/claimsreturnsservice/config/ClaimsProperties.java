package tn.esprit.pharmflow.claimsreturnsservice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** All business delays and thresholds, bound from the {@code claims.*} keys of application.properties. */
@ConfigurationProperties(prefix = "claims")
public record ClaimsProperties(
        @DefaultValue("7") int delaiReclamationJours,
        @DefaultValue("48") int delaiReponseFournisseurHeures,
        @DefaultValue("3") int delaiContestationJours,
        @DefaultValue("3") int seuilPeremptionMois,
        @DefaultValue("15") int delaiRemiseRetourJours,
        @DefaultValue Remplacement remplacement,
        @DefaultValue Security security) {

    public record Remplacement(@DefaultValue("10") int maxTentatives) {
    }

    /**
     * enabled=false (default, Keycloak not wired yet in PharmaFlow): the caller comes from X-User-* headers.
     * enabled=true: Keycloak JWT; the pharmacy / supplier ids are read from these claims.
     */
    public record Security(@DefaultValue("false") boolean enabled,
                           @DefaultValue("pharmacie_id") String pharmacieIdClaim,
                           @DefaultValue("fournisseur_id") String fournisseurIdClaim) {
    }
}

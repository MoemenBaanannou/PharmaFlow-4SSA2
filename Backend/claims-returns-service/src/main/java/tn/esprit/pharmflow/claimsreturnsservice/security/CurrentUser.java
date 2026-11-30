package tn.esprit.pharmflow.claimsreturnsservice.security;

import java.util.UUID;

/** The authenticated caller, whatever the source (Keycloak JWT or X-User-* headers). */
public record CurrentUser(String id, Role role, UUID pharmacieId, UUID fournisseurId) {

    public static final String SYSTEME = "SYSTEME";

    /** Value written in HistoriqueStatut.auteur. */
    public String auteur() {
        return role + ":" + id;
    }
}

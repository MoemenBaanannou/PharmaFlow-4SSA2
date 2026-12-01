package tn.pharmaflow.supplier_service.web;

import java.security.Principal;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import tn.pharmaflow.supplier_service.security.SupplierSecurityProperties;
import org.springframework.web.server.ResponseStatusException;

@Component
public class IdentiteRequete {
    private final SupplierSecurityProperties proprietes;

    public IdentiteRequete(SupplierSecurityProperties proprietes) { this.proprietes = proprietes; }

    public JwtAuthenticationToken exigerAuthentification(Principal principal) {
        if (!(principal instanceof JwtAuthenticationToken authentification) || !authentification.isAuthenticated()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Un JWT Bearer valide est requis.");
        }
        return authentification;
    }

    public UUID exiger(Principal principal) {
        var authentification = exigerAuthentification(principal);
        try {
            Object valeur = authentification.getToken().getClaims().get(proprietes.fournisseurIdClaim());
            if (!(valeur instanceof String texte)) throw new IllegalArgumentException();
            UUID identite = UUID.fromString(texte);
            if (!identite.toString().equalsIgnoreCase(texte)) throw new IllegalArgumentException();
            return identite;
        } catch (IllegalArgumentException | NullPointerException exception) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Identite fournisseur signee absente ou invalide.");
        }
    }
}

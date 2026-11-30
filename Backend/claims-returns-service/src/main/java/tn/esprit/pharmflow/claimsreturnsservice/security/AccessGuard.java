package tn.esprit.pharmflow.claimsreturnsservice.security;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tn.esprit.pharmflow.claimsreturnsservice.entity.Reclamation;
import tn.esprit.pharmflow.claimsreturnsservice.exception.AccesRefuseException;

import java.util.Objects;

/**
 * Business authorization, checked inside the service (not only at the gateway):
 * a pharmacy only touches its own claims, a supplier only the claims about it.
 */
@Component
@RequiredArgsConstructor
public class AccessGuard {

    private final CurrentUserProvider currentUserProvider;

    public CurrentUser utilisateur() {
        return currentUserProvider.current();
    }

    public CurrentUser exigerRole(Role role) {
        CurrentUser user = currentUserProvider.current();
        if (user.role() != role) {
            throw new AccesRefuseException("Role " + role + " required");
        }
        return user;
    }

    public CurrentUser exigerPharmacienProprietaire(Reclamation r) {
        CurrentUser user = exigerRole(Role.PHARMACIEN);
        if (!Objects.equals(user.pharmacieId(), r.getPharmacieId())) {
            throw new AccesRefuseException("Claim " + r.getId() + " does not belong to your pharmacy");
        }
        return user;
    }

    public CurrentUser exigerFournisseurConcerne(Reclamation r) {
        CurrentUser user = exigerRole(Role.FOURNISSEUR);
        if (!Objects.equals(user.fournisseurId(), r.getFournisseurId())) {
            throw new AccesRefuseException("Claim " + r.getId() + " does not concern your company");
        }
        return user;
    }

    public CurrentUser exigerAdmin() {
        return exigerRole(Role.ADMIN);
    }

    public void exigerLecture(Reclamation r) {
        CurrentUser user = currentUserProvider.current();
        boolean autorise = switch (user.role()) {
            case ADMIN -> true;
            case PHARMACIEN -> Objects.equals(user.pharmacieId(), r.getPharmacieId());
            case FOURNISSEUR -> Objects.equals(user.fournisseurId(), r.getFournisseurId());
        };
        if (!autorise) {
            throw new AccesRefuseException("You cannot read claim " + r.getId());
        }
    }
}

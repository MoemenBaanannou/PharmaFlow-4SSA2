package tn.esprit.pharmflow.claimsreturnsservice.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import tn.esprit.pharmflow.claimsreturnsservice.entity.Issue;
import tn.esprit.pharmflow.claimsreturnsservice.entity.TypeLigne;

import java.util.List;
import java.util.UUID;

/** Request bodies of the REST API. */
public final class Requests {

    private Requests() {
    }

    public record CreerReclamation(@NotNull UUID commandeId, String motifGeneral, String preuveUrl) {
    }

    /** prixUnitaire and medicamentId are NOT accepted: they are copied from the Order service. */
    public record AjouterLigne(@NotNull UUID ligneCommandeId,
                               @NotBlank String numeroLot,
                               @NotNull TypeLigne type,
                               @NotNull @Positive Integer quantiteReclamee) {
    }

    /** quantiteAcceptee == claimed: accepted; 0 < q < claimed: partially accepted; 0: refused (reason required). */
    public record DecisionLigne(@NotNull UUID ligneId,
                                @NotNull @Min(0) Integer quantiteAcceptee,
                                String motifRefus) {
    }

    public record Decision(@NotEmpty List<@Valid DecisionLigne> lignes, String commentaire) {
    }

    public record Contestation(@NotBlank String motif) {
    }

    public record ChangerIssue(@NotNull Issue issue) {
    }

    /** The supplier counts every returned line. */
    public record ReceptionRetour(@NotEmpty List<@Valid LigneRecue> lignes) {
    }

    public record LigneRecue(@NotNull UUID ligneRetourId, @NotNull @Min(0) Integer quantiteRecue) {
    }

    /** One line of the return authorization is destroyed on site instead of being sent back. */
    public record Destruction(@NotNull UUID ligneRetourId, @NotBlank String referenceCertificatDestruction) {
    }
}

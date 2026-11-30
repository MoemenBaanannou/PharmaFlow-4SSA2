package tn.esprit.pharmflow.claimsreturnsservice.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Getter
@Setter
@NoArgsConstructor
public class LigneReclamation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Reclamation reclamation;

    private UUID ligneCommandeId;
    private UUID medicamentId;
    private String numeroLot;
    /** Expiry date of the lot, copied from Inventory (used by the PEREMPTION_PROCHE rule). */
    private LocalDate dateExpirationLot;

    @Enumerated(EnumType.STRING)
    private TypeLigne type;

    private Integer quantiteReclamee;
    private Integer quantiteAcceptee;

    /** Copied from the Order service (prixUnitaireConvenu), never typed by a user. */
    @Column(precision = 12, scale = 3)
    private BigDecimal prixUnitaire;

    @Enumerated(EnumType.STRING)
    private StatutLigne statutLigne = StatutLigne.EN_ATTENTE;

    private String motifRefus;
    private boolean acceptationAutomatique;

    @Enumerated(EnumType.STRING)
    private Issue issue;

    @Enumerated(EnumType.STRING)
    private StatutIssue statutIssue = StatutIssue.A_LANCER;

    @OneToOne(mappedBy = "ligneReclamation")
    private LigneRetour ligneRetour;

    @OneToOne(mappedBy = "ligne")
    private Avoir avoir;

    public boolean estAcceptee() {
        return statutLigne == StatutLigne.ACCEPTEE || statutLigne == StatutLigne.PARTIELLEMENT_ACCEPTEE;
    }

    public void accepterAutomatiquement() {
        appliquerDecision(quantiteReclamee, null);
        acceptationAutomatique = true;
    }

    /** Accept (qa == claimed), partially accept (0 < qa < claimed) or refuse (qa == 0). */
    public void appliquerDecision(int qa, String motif) {
        quantiteAcceptee = qa;
        motifRefus = motif;
        if (qa == 0) {
            statutLigne = StatutLigne.REFUSEE;
        } else if (qa == quantiteReclamee) {
            statutLigne = StatutLigne.ACCEPTEE;
        } else {
            statutLigne = StatutLigne.PARTIELLEMENT_ACCEPTEE;
        }
    }

    public BigDecimal montant(int quantite) {
        return prixUnitaire.multiply(BigDecimal.valueOf(quantite));
    }
}

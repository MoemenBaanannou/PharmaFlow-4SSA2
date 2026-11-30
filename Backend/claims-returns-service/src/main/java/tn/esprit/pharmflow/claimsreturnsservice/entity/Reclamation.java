package tn.esprit.pharmflow.claimsreturnsservice.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import tn.esprit.pharmflow.claimsreturnsservice.exception.RessourceIntrouvableException;
import tn.esprit.pharmflow.claimsreturnsservice.exception.TransitionIllegaleException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Entity
@Getter
@Setter
@NoArgsConstructor
public class Reclamation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(unique = true)
    private String reference;

    /** Ids owned by other services (UUID like everywhere in PharmaFlow; Delivery uses String ids). */
    private UUID commandeId;
    private String livraisonId;
    private UUID pharmacieId;
    private UUID fournisseurId;

    @Enumerated(EnumType.STRING)
    private StatutReclamation statut = StatutReclamation.BROUILLON;

    private String motifGeneral;
    private String preuveUrl;

    private LocalDateTime dateCreation;
    /** Reception date of the delivery, copied from Delivery: start of the claim deadline. */
    private LocalDateTime dateReception;
    private LocalDateTime dateSoumission;
    private LocalDateTime dateDecisionFournisseur;
    private LocalDateTime dateLimiteReponseFournisseur;

    private boolean contestee;
    private String motifContestation;
    private String decisionAdmin;

    /** True once the decision can no longer change: outcomes (credits, returns, replacement) are launched. */
    private boolean decisionFinale;

    @OneToMany(mappedBy = "reclamation", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<LigneReclamation> lignes = new ArrayList<>();

    @OneToMany(mappedBy = "reclamation", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("date ASC")
    private List<HistoriqueStatut> historique = new ArrayList<>();

    @OneToMany(mappedBy = "reclamation", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("dateDecision ASC")
    private List<DecisionReclamation> decisions = new ArrayList<>();

    @OneToMany(mappedBy = "reclamation", cascade = CascadeType.ALL)
    private List<Avoir> avoirs = new ArrayList<>();

    @OneToMany(mappedBy = "reclamation", cascade = CascadeType.ALL)
    private List<RemplacementDemande> remplacements = new ArrayList<>();

    @OneToOne(mappedBy = "reclamation", cascade = CascadeType.ALL)
    private AutorisationRetour autorisationRetour;

    /**
     * The only way to change the status: checks the state machine and writes the history row.
     */
    public void transitionVers(StatutReclamation cible, String auteur, String commentaire, LocalDateTime date) {
        if (!statut.peutPasserA(cible)) {
            throw new TransitionIllegaleException(
                    "Illegal transition " + statut + " -> " + cible + " for claim " + reference);
        }
        historique.add(new HistoriqueStatut(this, statut, cible, auteur, commentaire, date));
        statut = cible;
    }

    /** Fails with a 409 if the claim is not in one of the expected statuses. */
    public void exigerStatut(StatutReclamation... attendus) {
        if (!Arrays.asList(attendus).contains(statut)) {
            throw new TransitionIllegaleException("Claim " + reference + " is " + statut
                    + ", expected " + Arrays.toString(attendus));
        }
    }

    public void ajouterLigne(LigneReclamation ligne) {
        ligne.setReclamation(this);
        lignes.add(ligne);
    }

    public LigneReclamation ligne(UUID ligneId) {
        return lignes.stream()
                .filter(l -> ligneId.equals(l.getId()))
                .findFirst()
                .orElseThrow(() -> new RessourceIntrouvableException(
                        "Line " + ligneId + " not found in claim " + reference));
    }

    public boolean toutesLignesSont(TypeLigne type) {
        return !lignes.isEmpty() && lignes.stream().allMatch(l -> l.getType() == type);
    }

    /** Global status derived from the line decisions. */
    public StatutReclamation statutCalculeDepuisLignes() {
        if (lignes.stream().allMatch(l -> l.getStatutLigne() == StatutLigne.ACCEPTEE)) {
            return StatutReclamation.ACCEPTEE;
        }
        if (lignes.stream().allMatch(l -> l.getStatutLigne() == StatutLigne.REFUSEE)) {
            return StatutReclamation.REFUSEE;
        }
        return StatutReclamation.PARTIELLEMENT_ACCEPTEE;
    }

    public void ajouterDecision(DecisionReclamation decision) {
        decision.setReclamation(this);
        decisions.add(decision);
    }

    public void ajouterAvoir(Avoir avoir) {
        avoir.setReclamation(this);
        avoirs.add(avoir);
    }

    public void ajouterRemplacement(RemplacementDemande demande) {
        demande.setReclamation(this);
        remplacements.add(demande);
    }

    public boolean remplacementCree() {
        return remplacements.stream().anyMatch(r -> r.getStatut() == StatutRemplacement.CREEE);
    }
}

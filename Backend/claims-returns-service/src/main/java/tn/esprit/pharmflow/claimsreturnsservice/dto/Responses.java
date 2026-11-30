package tn.esprit.pharmflow.claimsreturnsservice.dto;

import tn.esprit.pharmflow.claimsreturnsservice.entity.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** Response bodies of the REST API (entities are never exposed directly). */
public final class Responses {

    private Responses() {
    }

    public record ReclamationResume(UUID id, String reference, UUID commandeId, UUID pharmacieId,
                                    UUID fournisseurId, StatutReclamation statut, LocalDateTime dateCreation,
                                    LocalDateTime dateSoumission, int nombreLignes) {
    }

    public record ReclamationDetail(UUID id, String reference, UUID commandeId, String livraisonId,
                                    UUID pharmacieId, UUID fournisseurId, StatutReclamation statut,
                                    String motifGeneral, String preuveUrl, LocalDateTime dateCreation,
                                    LocalDateTime dateReception, LocalDateTime dateSoumission,
                                    LocalDateTime dateDecisionFournisseur,
                                    LocalDateTime dateLimiteReponseFournisseur, boolean contestee,
                                    String motifContestation, String decisionAdmin, boolean decisionFinale,
                                    List<Ligne> lignes, List<Historique> historique, List<Decision> decisions,
                                    AutorisationRetourDto retour, List<AvoirDto> avoirs,
                                    List<Remplacement> remplacements) {
    }

    public record Ligne(UUID id, UUID ligneCommandeId, UUID medicamentId, String numeroLot,
                        LocalDate dateExpirationLot, TypeLigne type, Integer quantiteReclamee,
                        Integer quantiteAcceptee, BigDecimal prixUnitaire, StatutLigne statutLigne,
                        String motifRefus, boolean acceptationAutomatique, Issue issue, StatutIssue statutIssue) {
    }

    public record Historique(StatutReclamation ancienStatut, StatutReclamation nouveauStatut, String auteur,
                             String commentaire, LocalDateTime date) {
    }

    public record Decision(StatutReclamation resultat, String roleDecideur, String decideurKeycloakId,
                           String justification, LocalDateTime dateDecision) {
    }

    public record AutorisationRetourDto(UUID id, UUID reclamationId, String reference, ModeRetour modeRetour,
                                        StatutRetour statut, LocalDate dateLimite, boolean enRetard,
                                        String livraisonRetourId, LocalDateTime dateRemise,
                                        LocalDateTime dateReception, List<LigneRetourDto> lignes) {
    }

    public record LigneRetourDto(UUID id, UUID ligneReclamationId, UUID medicamentId, String numeroLot,
                                 Integer quantiteAutorisee, Integer quantiteRecue, boolean detruite,
                                 String referenceCertificatDestruction) {
    }

    public record AvoirDto(UUID id, UUID reclamationId, UUID ligneReclamationId, UUID pharmacieId,
                           BigDecimal montant, StatutAvoir statut, LocalDateTime dateEmission) {
    }

    public record Remplacement(UUID id, UUID commandeRemplacementId, StatutRemplacement statut,
                               int nombreTentatives, String derniereErreur,
                               LocalDateTime dateLivraisonRemplacement) {
    }
}

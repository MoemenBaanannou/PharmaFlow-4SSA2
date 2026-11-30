package tn.esprit.pharmflow.claimsreturnsservice.dto;

import tn.esprit.pharmflow.claimsreturnsservice.dto.Responses.*;
import tn.esprit.pharmflow.claimsreturnsservice.entity.*;

public final class DtoMapper {

    private DtoMapper() {
    }

    public static ReclamationResume resume(Reclamation r) {
        return new ReclamationResume(r.getId(), r.getReference(), r.getCommandeId(), r.getPharmacieId(),
                r.getFournisseurId(), r.getStatut(), r.getDateCreation(), r.getDateSoumission(), r.getLignes().size());
    }

    public static ReclamationDetail detail(Reclamation r) {
        return new ReclamationDetail(r.getId(), r.getReference(), r.getCommandeId(), r.getLivraisonId(),
                r.getPharmacieId(), r.getFournisseurId(), r.getStatut(), r.getMotifGeneral(), r.getPreuveUrl(),
                r.getDateCreation(), r.getDateReception(), r.getDateSoumission(), r.getDateDecisionFournisseur(),
                r.getDateLimiteReponseFournisseur(), r.isContestee(), r.getMotifContestation(), r.getDecisionAdmin(),
                r.isDecisionFinale(),
                r.getLignes().stream().map(DtoMapper::ligne).toList(),
                r.getHistorique().stream().map(DtoMapper::historique).toList(),
                r.getDecisions().stream().map(DtoMapper::decision).toList(),
                r.getAutorisationRetour() == null ? null : retour(r.getAutorisationRetour()),
                r.getAvoirs().stream().map(DtoMapper::avoir).toList(),
                r.getRemplacements().stream().map(DtoMapper::remplacement).toList());
    }

    public static Ligne ligne(LigneReclamation l) {
        return new Ligne(l.getId(), l.getLigneCommandeId(), l.getMedicamentId(), l.getNumeroLot(),
                l.getDateExpirationLot(), l.getType(), l.getQuantiteReclamee(), l.getQuantiteAcceptee(),
                l.getPrixUnitaire(), l.getStatutLigne(), l.getMotifRefus(), l.isAcceptationAutomatique(),
                l.getIssue(), l.getStatutIssue());
    }

    public static Historique historique(HistoriqueStatut h) {
        return new Historique(h.getAncienStatut(), h.getNouveauStatut(), h.getAuteur(), h.getCommentaire(),
                h.getDate());
    }

    public static Decision decision(DecisionReclamation d) {
        return new Decision(d.getResultat(), d.getRoleDecideur(), d.getDecideurKeycloakId(), d.getJustification(),
                d.getDateDecision());
    }

    public static AutorisationRetourDto retour(AutorisationRetour a) {
        return new AutorisationRetourDto(a.getId(), a.getReclamation().getId(), a.getReference(), a.getModeRetour(),
                a.getStatut(), a.getDateLimite(), a.isEnRetard(), a.getLivraisonRetourId(), a.getDateRemise(),
                a.getDateReception(), a.getLignes().stream().map(DtoMapper::ligneRetour).toList());
    }

    public static LigneRetourDto ligneRetour(LigneRetour l) {
        LigneReclamation lr = l.getLigneReclamation();
        return new LigneRetourDto(l.getId(), lr.getId(), lr.getMedicamentId(), lr.getNumeroLot(),
                l.getQuantiteAutorisee(), l.getQuantiteRecue(), l.isDetruite(), l.getReferenceCertificatDestruction());
    }

    public static AvoirDto avoir(Avoir a) {
        return new AvoirDto(a.getId(), a.getReclamation().getId(), a.getLigne().getId(),
                a.getReclamation().getPharmacieId(), a.getMontant(), a.getStatut(), a.getDateEmission());
    }

    public static Remplacement remplacement(RemplacementDemande d) {
        return new Remplacement(d.getId(), d.getCommandeRemplacementId(), d.getStatut(), d.getNombreTentatives(),
                d.getDerniereErreur(), d.getDateLivraisonRemplacement());
    }
}

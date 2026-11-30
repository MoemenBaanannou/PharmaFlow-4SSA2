package tn.esprit.pharmflow.claimsreturnsservice.service;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.pharmflow.claimsreturnsservice.config.ClaimsProperties;
import tn.esprit.pharmflow.claimsreturnsservice.dto.DtoMapper;
import tn.esprit.pharmflow.claimsreturnsservice.dto.Requests;
import tn.esprit.pharmflow.claimsreturnsservice.dto.Responses.ReclamationDetail;
import tn.esprit.pharmflow.claimsreturnsservice.entity.*;
import tn.esprit.pharmflow.claimsreturnsservice.event.ClaimsEvent;
import tn.esprit.pharmflow.claimsreturnsservice.exception.RegleMetierException;
import tn.esprit.pharmflow.claimsreturnsservice.repository.ReclamationRepository;
import tn.esprit.pharmflow.claimsreturnsservice.security.AccessGuard;
import tn.esprit.pharmflow.claimsreturnsservice.security.CurrentUser;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

import static tn.esprit.pharmflow.claimsreturnsservice.entity.StatutReclamation.*;

/** Decisions on a claim: UC4 supplier review, UC5 escalation, UC7 admin arbitration. */
@Service
@Transactional
@RequiredArgsConstructor
public class DecisionService {

    private final ReclamationRepository reclamationRepository;
    private final IssueService issueService;
    private final AccessGuard accessGuard;
    private final ClaimsProperties properties;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    // ---------------------------------------------------------------- UC4: supplier

    public ReclamationDetail prendreEnCharge(UUID reclamationId) {
        Reclamation r = reclamationRepository.getOrThrow(reclamationId);
        CurrentUser user = accessGuard.exigerFournisseurConcerne(r);
        r.transitionVers(EN_COURS, user.auteur(), "Taken over by the supplier", LocalDateTime.now(clock));
        return DtoMapper.detail(r);
    }

    public ReclamationDetail deciderFournisseur(UUID reclamationId, Requests.Decision decision) {
        Reclamation r = reclamationRepository.getOrThrow(reclamationId);
        CurrentUser user = accessGuard.exigerFournisseurConcerne(r);
        r.exigerStatut(EN_COURS);
        appliquerDecisions(r, decision.lignes(), false);

        LocalDateTime now = LocalDateTime.now(clock);
        StatutReclamation resultat = r.statutCalculeDepuisLignes();
        r.setDateDecisionFournisseur(now);
        r.transitionVers(resultat, user.auteur(), decision.commentaire(), now);
        r.ajouterDecision(new DecisionReclamation(resultat, "FOURNISSEUR", user.id(), decision.commentaire(), now));
        events.publishEvent(ClaimsEvent.ReclamationTraitee.of(r));
        // Nothing to contest when everything is accepted: the decision is final right away.
        if (resultat == ACCEPTEE) {
            issueService.executerDecisionFinale(r);
        }
        return DtoMapper.detail(r);
    }

    // ---------------------------------------------------------------- UC7: admin

    public ReclamationDetail arbitrer(UUID reclamationId, Requests.Decision decision) {
        Reclamation r = reclamationRepository.getOrThrow(reclamationId);
        CurrentUser user = accessGuard.exigerAdmin();
        r.exigerStatut(EN_LITIGE);
        if (decision.commentaire() == null || decision.commentaire().isBlank()) {
            throw new RegleMetierException("The admin decision must be justified (commentaire)");
        }
        appliquerDecisions(r, decision.lignes(), true);

        LocalDateTime now = LocalDateTime.now(clock);
        StatutReclamation resultat = r.statutCalculeDepuisLignes();
        r.setDecisionAdmin(decision.commentaire());
        r.transitionVers(resultat, user.auteur(), decision.commentaire(), now);
        r.ajouterDecision(new DecisionReclamation(resultat, "ADMIN", user.id(), decision.commentaire(), now));
        events.publishEvent(ClaimsEvent.ReclamationTraitee.of(r));
        issueService.executerDecisionFinale(r);
        return DtoMapper.detail(r);
    }

    // ---------------------------------------------------------------- shared decision rules

    private void appliquerDecisions(Reclamation r, List<Requests.DecisionLigne> decisions, boolean parAdmin) {
        for (Requests.DecisionLigne d : decisions) {
            LigneReclamation ligne = r.ligne(d.ligneId());
            verifierDecisionLigne(ligne, d, parAdmin);
            ligne.appliquerDecision(d.quantiteAcceptee(), d.motifRefus());
        }
        boolean resteEnAttente = r.getLignes().stream().anyMatch(l -> l.getStatutLigne() == StatutLigne.EN_ATTENTE);
        if (resteEnAttente) {
            throw new RegleMetierException("Every pending line must be decided");
        }
    }

    private void verifierDecisionLigne(LigneReclamation ligne, Requests.DecisionLigne d, boolean parAdmin) {
        if (d.quantiteAcceptee() > ligne.getQuantiteReclamee()) {
            throw new RegleMetierException("Line " + ligne.getId() + ": accepted quantity "
                    + d.quantiteAcceptee() + " exceeds claimed quantity " + ligne.getQuantiteReclamee());
        }
        if (d.quantiteAcceptee() == 0 && (d.motifRefus() == null || d.motifRefus().isBlank())) {
            throw new RegleMetierException("Line " + ligne.getId() + ": a refusal reason is mandatory");
        }
        if (!parAdmin && ligne.isAcceptationAutomatique()) {
            throw new RegleMetierException("Line " + ligne.getId() + " was accepted automatically");
        }
    }

    // ---------------------------------------------------------------- schedulers

    /** UC5: the supplier did not answer before its deadline. */
    public int escaladerReclamationsSansReponse() {
        LocalDateTime now = LocalDateTime.now(clock);
        List<Reclamation> enRetard = reclamationRepository.findByStatutInAndDateLimiteReponseFournisseurBefore(
                EnumSet.of(SOUMISE, EN_COURS), now);
        for (Reclamation r : enRetard) {
            String motif = "Supplier did not answer in time";
            r.transitionVers(EN_LITIGE, CurrentUser.SYSTEME, motif, now);
            events.publishEvent(ClaimsEvent.ReclamationEnLitige.of(r, motif));
        }
        return enRetard.size();
    }

    /** A supplier decision that was not contested within the delay becomes final. */
    public int finaliserDecisionsNonContestees() {
        LocalDateTime limite = LocalDateTime.now(clock).minusDays(properties.delaiContestationJours());
        List<Reclamation> aFinaliser = reclamationRepository
                .findByStatutInAndDecisionFinaleFalseAndDateDecisionFournisseurBefore(
                        EnumSet.of(REFUSEE, PARTIELLEMENT_ACCEPTEE), limite);
        aFinaliser.forEach(issueService::executerDecisionFinale);
        return aFinaliser.size();
    }
}

package tn.esprit.pharmflow.claimsreturnsservice.service;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.pharmflow.claimsreturnsservice.entity.*;
import tn.esprit.pharmflow.claimsreturnsservice.event.ClaimsEvent;
import tn.esprit.pharmflow.claimsreturnsservice.security.CurrentUser;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.EnumSet;

/** UC10: a claim closes itself when every accepted line's outcome is finished. */
@Service
@Transactional
@RequiredArgsConstructor
public class ClotureService {

    private static final EnumSet<StatutReclamation> STATUTS_DECIDES = EnumSet.of(
            StatutReclamation.ACCEPTEE, StatutReclamation.PARTIELLEMENT_ACCEPTEE, StatutReclamation.REFUSEE);

    private final ApplicationEventPublisher events;
    private final Clock clock;

    public void cloturerSiTermine(Reclamation r) {
        if (!r.isDecisionFinale() || !STATUTS_DECIDES.contains(r.getStatut())) {
            return;
        }
        boolean toutTermine = true;
        for (LigneReclamation ligne : r.getLignes()) {
            if (!ligne.estAcceptee()) {
                continue;
            }
            if (issueTerminee(ligne, r)) {
                ligne.setStatutIssue(StatutIssue.TERMINEE);
            } else {
                toutTermine = false;
            }
        }
        if (toutTermine) {
            r.transitionVers(StatutReclamation.CLOTUREE, CurrentUser.SYSTEME, "All outcomes completed",
                    LocalDateTime.now(clock));
            events.publishEvent(ClaimsEvent.ReclamationCloturee.of(r));
        }
    }

    /** Finished = credit EMIS, replacement CREEE and return VERIFIE_* / line destroyed, for the parts the outcome has. */
    static boolean issueTerminee(LigneReclamation ligne, Reclamation r) {
        Issue issue = ligne.getIssue();
        boolean avoirOk = !issue.avecAvoir()
                || (ligne.getAvoir() != null && ligne.getAvoir().getStatut() == StatutAvoir.EMIS);
        boolean retourOk = !issue.avecRetour()
                || (ligne.getLigneRetour() != null && ligne.getLigneRetour().estTerminee());
        boolean remplacementOk = !issue.avecRemplacement() || r.remplacementCree();
        return avoirOk && retourOk && remplacementOk;
    }
}

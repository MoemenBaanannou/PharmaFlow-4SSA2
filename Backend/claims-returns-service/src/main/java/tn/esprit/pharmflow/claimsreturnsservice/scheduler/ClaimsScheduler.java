package tn.esprit.pharmflow.claimsreturnsservice.scheduler;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tn.esprit.pharmflow.claimsreturnsservice.service.DecisionService;
import tn.esprit.pharmflow.claimsreturnsservice.service.IssueService;
import tn.esprit.pharmflow.claimsreturnsservice.service.RetourService;

/** Time-based rules. Each job calls one transactional service method. Disabled by claims.scheduler.enabled=false. */
@Slf4j
@Component
@RequiredArgsConstructor
public class ClaimsScheduler {

    private final DecisionService decisionService;
    private final IssueService issueService;
    private final RetourService retourService;

    /** UC5: SOUMISE / EN_COURS past the supplier deadline -> EN_LITIGE. */
    @Scheduled(fixedDelayString = "${claims.scheduler.escalade-fixed-delay:PT5M}")
    public void escaladerReclamationsSansReponse() {
        log(decisionService.escaladerReclamationsSansReponse(), "claim(s) escalated to EN_LITIGE");
    }

    /** Supplier decisions not contested in time become final (outcomes are launched). */
    @Scheduled(fixedDelayString = "${claims.scheduler.decision-finale-fixed-delay:PT15M}")
    public void finaliserDecisionsNonContestees() {
        log(decisionService.finaliserDecisionsNonContestees(), "decision(s) made final");
    }

    /** UC8: retry replacement orders that could not be created (Order service down). */
    @Scheduled(fixedDelayString = "${claims.scheduler.remplacement-retry-fixed-delay:PT2M}")
    public void relancerRemplacements() {
        log(issueService.relancerRemplacementsEnAttente(), "replacement order(s) retried");
    }

    /** UC9: returns not handed over before the deadline -> admin alert. */
    @Scheduled(cron = "${claims.scheduler.retours-retard-cron:0 0 8 * * *}")
    public void signalerRetoursEnRetard() {
        log(retourService.signalerRetoursEnRetard(), "overdue return(s) flagged");
    }

    private void log(int count, String what) {
        if (count > 0) {
            log.info("Scheduler: {} {}", count, what);
        }
    }
}

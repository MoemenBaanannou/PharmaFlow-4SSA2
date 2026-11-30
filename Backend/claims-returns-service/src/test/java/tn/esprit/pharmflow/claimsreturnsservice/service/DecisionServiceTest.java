package tn.esprit.pharmflow.claimsreturnsservice.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import tn.esprit.pharmflow.claimsreturnsservice.dto.Requests;
import tn.esprit.pharmflow.claimsreturnsservice.dto.Requests.DecisionLigne;
import tn.esprit.pharmflow.claimsreturnsservice.entity.*;
import tn.esprit.pharmflow.claimsreturnsservice.event.ClaimsEvent;
import tn.esprit.pharmflow.claimsreturnsservice.exception.AccesRefuseException;
import tn.esprit.pharmflow.claimsreturnsservice.exception.RegleMetierException;
import tn.esprit.pharmflow.claimsreturnsservice.exception.TransitionIllegaleException;
import tn.esprit.pharmflow.claimsreturnsservice.repository.ReclamationRepository;
import tn.esprit.pharmflow.claimsreturnsservice.security.AccessGuard;
import tn.esprit.pharmflow.claimsreturnsservice.security.CurrentUser;
import tn.esprit.pharmflow.claimsreturnsservice.security.CurrentUserProvider;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static tn.esprit.pharmflow.claimsreturnsservice.service.Fixtures.*;

@ExtendWith(MockitoExtension.class)
class DecisionServiceTest {

    @Mock ReclamationRepository reclamationRepository;
    @Mock IssueService issueService;
    @Mock CurrentUserProvider currentUserProvider;
    @Mock ApplicationEventPublisher events;

    DecisionService service;
    Reclamation r;

    @BeforeEach
    void setUp() {
        service = new DecisionService(reclamationRepository, issueService, new AccessGuard(currentUserProvider),
                properties(), events, clock());
        r = reclamation(StatutReclamation.EN_COURS);
        ligne(r, 1, TypeLigne.ENDOMMAGE, 5);
        ligne(r, 2, TypeLigne.MANQUANT, 2);
    }

    private void connecte(CurrentUser user) {
        when(currentUserProvider.current()).thenReturn(user);
    }

    private void charge() {
        when(reclamationRepository.getOrThrow(RECLAMATION_ID)).thenReturn(r);
    }

    private Requests.Decision decision(DecisionLigne... lignes) {
        return new Requests.Decision(List.of(lignes), "decision");
    }

    @Test
    void partialDecision_computesGlobalStatus_andWaitsForContestWindow() {
        connecte(FOURNISSEUR);
        charge();

        service.deciderFournisseur(RECLAMATION_ID,
                decision(new DecisionLigne(ligneId(1), 3, null), new DecisionLigne(ligneId(2), 0, "Delivered")));

        assertThat(r.getStatut()).isEqualTo(StatutReclamation.PARTIELLEMENT_ACCEPTEE);
        assertThat(r.ligne(ligneId(1)).getStatutLigne()).isEqualTo(StatutLigne.PARTIELLEMENT_ACCEPTEE);
        assertThat(r.ligne(ligneId(2)).getStatutLigne()).isEqualTo(StatutLigne.REFUSEE);
        assertThat(r.getDateDecisionFournisseur()).isEqualTo(NOW);
        assertThat(r.getDecisions()).singleElement()
                .satisfies(d -> assertThat(d.getDecideurKeycloakId()).isEqualTo("f1"));
        verify(events).publishEvent(any(ClaimsEvent.ReclamationTraitee.class));
        verifyNoInteractions(issueService);
    }

    @Test
    void allAccepted_isFinalImmediately() {
        connecte(FOURNISSEUR);
        charge();

        service.deciderFournisseur(RECLAMATION_ID,
                decision(new DecisionLigne(ligneId(1), 5, null), new DecisionLigne(ligneId(2), 2, null)));

        assertThat(r.getStatut()).isEqualTo(StatutReclamation.ACCEPTEE);
        verify(issueService).executerDecisionFinale(r);
    }

    @Test
    void allRefused_isRefused() {
        connecte(FOURNISSEUR);
        charge();

        service.deciderFournisseur(RECLAMATION_ID,
                decision(new DecisionLigne(ligneId(1), 0, "No"), new DecisionLigne(ligneId(2), 0, "No")));

        assertThat(r.getStatut()).isEqualTo(StatutReclamation.REFUSEE);
    }

    @Test
    void acceptedQuantityCannotExceedClaimed() {
        connecte(FOURNISSEUR);
        charge();

        assertThatThrownBy(() -> service.deciderFournisseur(RECLAMATION_ID,
                decision(new DecisionLigne(ligneId(1), 6, null), new DecisionLigne(ligneId(2), 2, null))))
                .hasMessageContaining("exceeds claimed quantity");
    }

    @Test
    void refusalReasonIsMandatory() {
        connecte(FOURNISSEUR);
        charge();

        assertThatThrownBy(() -> service.deciderFournisseur(RECLAMATION_ID,
                decision(new DecisionLigne(ligneId(1), 0, " "), new DecisionLigne(ligneId(2), 2, null))))
                .hasMessageContaining("refusal reason is mandatory");
    }

    @Test
    void everyPendingLineMustBeDecided() {
        connecte(FOURNISSEUR);
        charge();

        assertThatThrownBy(() -> service.deciderFournisseur(RECLAMATION_ID,
                decision(new DecisionLigne(ligneId(1), 5, null))))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("Every pending line");
    }

    @Test
    void supplierCanOnlyDecideOnItsOwnClaims() {
        connecte(AUTRE_FOURNISSEUR);
        charge();

        assertThatThrownBy(() -> service.deciderFournisseur(RECLAMATION_ID,
                decision(new DecisionLigne(ligneId(1), 5, null))))
                .isInstanceOf(AccesRefuseException.class);
    }

    @Test
    void decisionRequiresTakeOverFirst() {
        r.setStatut(StatutReclamation.SOUMISE);
        connecte(FOURNISSEUR);
        charge();

        assertThatThrownBy(() -> service.deciderFournisseur(RECLAMATION_ID,
                decision(new DecisionLigne(ligneId(1), 5, null))))
                .isInstanceOf(TransitionIllegaleException.class);
    }

    @Test
    void adminArbitration_isFinal() {
        r.ligne(ligneId(1)).appliquerDecision(3, null);
        r.ligne(ligneId(2)).appliquerDecision(0, "No");
        r.setStatut(StatutReclamation.EN_LITIGE);
        connecte(ADMIN);
        charge();

        service.arbitrer(RECLAMATION_ID, new Requests.Decision(
                List.of(new DecisionLigne(ligneId(1), 5, null), new DecisionLigne(ligneId(2), 2, null)),
                "Evidence is convincing"));

        assertThat(r.getStatut()).isEqualTo(StatutReclamation.ACCEPTEE);
        assertThat(r.getDecisionAdmin()).isEqualTo("Evidence is convincing");
        assertThat(r.getDecisions()).singleElement()
                .satisfies(d -> assertThat(d.getRoleDecideur()).isEqualTo("ADMIN"));
        verify(issueService).executerDecisionFinale(r);
    }

    @Test
    void onlyAdminArbitrates() {
        r.setStatut(StatutReclamation.EN_LITIGE);
        connecte(FOURNISSEUR);
        charge();

        assertThatThrownBy(() -> service.arbitrer(RECLAMATION_ID, decision(new DecisionLigne(ligneId(1), 5, null))))
                .isInstanceOf(AccesRefuseException.class);
    }

    @Test
    void escalation_supplierDidNotAnswerInTime() {
        when(reclamationRepository.findByStatutInAndDateLimiteReponseFournisseurBefore(any(), any()))
                .thenReturn(List.of(r));

        int count = service.escaladerReclamationsSansReponse();

        assertThat(count).isEqualTo(1);
        assertThat(r.getStatut()).isEqualTo(StatutReclamation.EN_LITIGE);
        assertThat(r.getHistorique()).last()
                .satisfies(h -> assertThat(h.getCommentaire()).isEqualTo("Supplier did not answer in time"));
        verify(events).publishEvent(any(ClaimsEvent.ReclamationEnLitige.class));
    }

    @Test
    void uncontestedDecisions_becomeFinal() {
        when(reclamationRepository.findByStatutInAndDecisionFinaleFalseAndDateDecisionFournisseurBefore(
                any(), any())).thenReturn(List.of(r));

        service.finaliserDecisionsNonContestees();

        verify(issueService).executerDecisionFinale(r);
    }
}

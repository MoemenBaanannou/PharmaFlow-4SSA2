package tn.esprit.pharmflow.claimsreturnsservice.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import tn.esprit.pharmflow.claimsreturnsservice.client.OrderGateway;
import tn.esprit.pharmflow.claimsreturnsservice.client.OrderGateway.ResultatRemplacement;
import tn.esprit.pharmflow.claimsreturnsservice.client.dto.CommandeRemplacementRequest;
import tn.esprit.pharmflow.claimsreturnsservice.entity.*;
import tn.esprit.pharmflow.claimsreturnsservice.event.ClaimsEvent;
import tn.esprit.pharmflow.claimsreturnsservice.exception.ConflitDistantException;
import tn.esprit.pharmflow.claimsreturnsservice.repository.AutorisationRetourRepository;
import tn.esprit.pharmflow.claimsreturnsservice.repository.RemplacementDemandeRepository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static tn.esprit.pharmflow.claimsreturnsservice.service.Fixtures.*;

@ExtendWith(MockitoExtension.class)
class IssueServiceTest {

    static final UUID COMMANDE_REMPLACEMENT = uuid(777);

    @Mock OrderGateway orderGateway;
    @Mock AutorisationRetourRepository autorisationRetourRepository;
    @Mock RemplacementDemandeRepository remplacementRepository;
    @Mock ApplicationEventPublisher events;

    IssueService service;
    Reclamation r;

    @BeforeEach
    void setUp() {
        ClotureService cloture = new ClotureService(events, clock());
        service = new IssueService(orderGateway, autorisationRetourRepository, remplacementRepository, cloture,
                properties(), events, clock());
        r = reclamation(StatutReclamation.ACCEPTEE);
    }

    @Test
    void creditAmount_isAcceptedQuantityTimesOrderPrice_andClaimClosesAutomatically() {
        ligneAcceptee(r, 1, TypeLigne.PEREMPTION_PROCHE, 5, 4, Issue.AVOIR);

        service.executerDecisionFinale(r);

        Avoir avoir = r.getAvoirs().get(0);
        assertThat(avoir.getMontant()).isEqualByComparingTo(new BigDecimal("10.000")); // 4 x 2.500
        assertThat(avoir.getStatut()).isEqualTo(StatutAvoir.EMIS);
        assertThat(r.getStatut()).isEqualTo(StatutReclamation.CLOTUREE);
        verify(events).publishEvent(any(ClaimsEvent.ReclamationCloturee.class));
    }

    @Test
    void creditWithReturn_waitsForReception_andReturnAuthorizationIsCreated() {
        ligneAcceptee(r, 1, TypeLigne.RAPPEL_LOT, 5, 5, Issue.RETOUR_AVOIR);
        ligneAcceptee(r, 2, TypeLigne.ENDOMMAGE, 3, 2, Issue.RETOUR_AVOIR);

        service.executerDecisionFinale(r);

        AutorisationRetour autorisation = r.getAutorisationRetour();
        assertThat(autorisation.getReference()).isEqualTo("RET-2026-0001");
        assertThat(autorisation.getStatut()).isEqualTo(StatutRetour.RETOUR_ACCEPTE);
        assertThat(autorisation.getModeRetour()).isEqualTo(ModeRetour.ENLEVEMENT_PROCHAINE_LIVRAISON);
        assertThat(autorisation.getDateLimite()).isEqualTo(NOW.toLocalDate().plusDays(15));
        assertThat(autorisation.getLignes()).extracting(LigneRetour::getQuantiteAutorisee).containsExactly(5, 2);
        assertThat(r.ligne(ligneId(1)).getAvoir().getStatut()).isEqualTo(StatutAvoir.EN_ATTENTE);
        assertThat(r.getStatut()).isEqualTo(StatutReclamation.ACCEPTEE);
        verify(events).publishEvent(any(ClaimsEvent.RetourAccepte.class));
    }

    @Test
    void returnWithReplacement_isAnExchangeOnTheSameTrip() {
        ligneAcceptee(r, 1, TypeLigne.ENDOMMAGE, 5, 5, Issue.RETOUR_REMPLACEMENT);
        when(orderGateway.creerCommandeRemplacement(any())).thenReturn(ResultatRemplacement.cree(COMMANDE_REMPLACEMENT));

        service.executerDecisionFinale(r);

        assertThat(r.getAutorisationRetour().getModeRetour()).isEqualTo(ModeRetour.ECHANGE_AVEC_REMPLACEMENT);
    }

    @Test
    void replacementCreated_storesOrderId_andClosesClaim() {
        ligneAcceptee(r, 1, TypeLigne.MANQUANT, 2, 2, Issue.REMPLACEMENT);
        when(orderGateway.creerCommandeRemplacement(any())).thenReturn(ResultatRemplacement.cree(COMMANDE_REMPLACEMENT));

        service.executerDecisionFinale(r);

        RemplacementDemande demande = r.getRemplacements().get(0);
        assertThat(demande.getStatut()).isEqualTo(StatutRemplacement.CREEE);
        assertThat(demande.getCommandeRemplacementId()).isEqualTo(COMMANDE_REMPLACEMENT);
        assertThat(r.getStatut()).isEqualTo(StatutReclamation.CLOTUREE);
    }

    @Test
    void orderDown_decisionIsKept_andRetryUsesSameIdempotencyKey() {
        ligneAcceptee(r, 1, TypeLigne.MANQUANT, 2, 2, Issue.REMPLACEMENT);
        when(orderGateway.creerCommandeRemplacement(any()))
                .thenReturn(ResultatRemplacement.enAttente("order-service unavailable"))
                .thenReturn(ResultatRemplacement.cree(COMMANDE_REMPLACEMENT));

        service.executerDecisionFinale(r);

        RemplacementDemande demande = r.getRemplacements().get(0);
        assertThat(demande.getStatut()).isEqualTo(StatutRemplacement.EN_ATTENTE);
        assertThat(demande.getNombreTentatives()).isEqualTo(1);
        assertThat(demande.getDerniereErreur()).contains("unavailable");
        assertThat(r.getStatut()).isEqualTo(StatutReclamation.ACCEPTEE); // not rolled back

        when(remplacementRepository.findByStatut(StatutRemplacement.EN_ATTENTE)).thenReturn(List.of(demande));
        service.relancerRemplacementsEnAttente();

        assertThat(demande.getStatut()).isEqualTo(StatutRemplacement.CREEE);
        assertThat(demande.getNombreTentatives()).isEqualTo(2);
        ArgumentCaptor<CommandeRemplacementRequest> captor = ArgumentCaptor.forClass(CommandeRemplacementRequest.class);
        verify(orderGateway, times(2)).creerCommandeRemplacement(captor.capture());
        assertThat(captor.getAllValues()).extracting(CommandeRemplacementRequest::reclamationId)
                .containsOnly(RECLAMATION_ID);
        assertThat(r.getStatut()).isEqualTo(StatutReclamation.CLOTUREE);
    }

    @Test
    void maxAttemptsReached_definitiveFailure_andAdminAlert() {
        ligneAcceptee(r, 1, TypeLigne.MANQUANT, 2, 2, Issue.REMPLACEMENT);
        RemplacementDemande demande = new RemplacementDemande();
        demande.setNombreTentatives(9);
        r.ajouterRemplacement(demande);
        r.setDecisionFinale(true);
        when(orderGateway.creerCommandeRemplacement(any())).thenReturn(ResultatRemplacement.enAttente("timeout"));

        service.tenterRemplacement(demande);

        assertThat(demande.getStatut()).isEqualTo(StatutRemplacement.ECHEC_DEFINITIF);
        assertThat(demande.getNombreTentatives()).isEqualTo(10);
        verify(events).publishEvent(any(ClaimsEvent.RemplacementEchec.class));
    }

    @Test
    void order409_noStock_switchesToCreditNote() {
        ligneAcceptee(r, 1, TypeLigne.MANQUANT, 2, 2, Issue.REMPLACEMENT);
        when(orderGateway.creerCommandeRemplacement(any())).thenThrow(new ConflitDistantException("409"));

        service.executerDecisionFinale(r);

        LigneReclamation ligne = r.ligne(ligneId(1));
        assertThat(r.getRemplacements().get(0).getStatut()).isEqualTo(StatutRemplacement.ECHEC_DEFINITIF);
        assertThat(ligne.getIssue()).isEqualTo(Issue.AVOIR);
        assertThat(ligne.getAvoir().getStatut()).isEqualTo(StatutAvoir.EMIS);
        assertThat(ligne.getAvoir().getMontant()).isEqualByComparingTo(new BigDecimal("5.000"));
        assertThat(r.getStatut()).isEqualTo(StatutReclamation.CLOTUREE);
    }

    @Test
    void order409_onExchange_returnBecomesAPickup() {
        ligneAcceptee(r, 1, TypeLigne.ENDOMMAGE, 2, 2, Issue.RETOUR_REMPLACEMENT);
        when(orderGateway.creerCommandeRemplacement(any())).thenThrow(new ConflitDistantException("409"));

        service.executerDecisionFinale(r);

        assertThat(r.ligne(ligneId(1)).getIssue()).isEqualTo(Issue.RETOUR_AVOIR);
        assertThat(r.getAutorisationRetour().getModeRetour()).isEqualTo(ModeRetour.ENLEVEMENT_PROCHAINE_LIVRAISON);
        assertThat(r.getStatut()).isEqualTo(StatutReclamation.ACCEPTEE); // goods still to come back
    }

    @Test
    void fullyRefusedFinalClaim_closesImmediately() {
        r.setStatut(StatutReclamation.REFUSEE);
        LigneReclamation l = ligne(r, 1, TypeLigne.ENDOMMAGE, 5);
        l.appliquerDecision(0, "No damage visible");

        service.executerDecisionFinale(r);

        assertThat(r.getStatut()).isEqualTo(StatutReclamation.CLOTUREE);
        verifyNoInteractions(orderGateway, autorisationRetourRepository);
    }

    @Test
    void replacementDeliveryEvent_isRecordedOnce() {
        RemplacementDemande demande = new RemplacementDemande();
        when(remplacementRepository.findByCommandeRemplacementId(COMMANDE_REMPLACEMENT))
                .thenReturn(Optional.of(demande));

        service.enregistrerLivraisonRemplacement(COMMANDE_REMPLACEMENT, NOW);
        service.enregistrerLivraisonRemplacement(COMMANDE_REMPLACEMENT, NOW.plusDays(1));

        assertThat(demande.getDateLivraisonRemplacement()).isEqualTo(NOW);
    }
}

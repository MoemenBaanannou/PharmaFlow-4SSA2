package tn.esprit.pharmflow.claimsreturnsservice.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import tn.esprit.pharmflow.claimsreturnsservice.client.DeliveryGateway;
import tn.esprit.pharmflow.claimsreturnsservice.client.InventoryGateway;
import tn.esprit.pharmflow.claimsreturnsservice.client.OrderGateway;
import tn.esprit.pharmflow.claimsreturnsservice.client.SupplierGateway;
import tn.esprit.pharmflow.claimsreturnsservice.client.dto.*;
import tn.esprit.pharmflow.claimsreturnsservice.dto.Requests;
import tn.esprit.pharmflow.claimsreturnsservice.dto.Responses.ReclamationDetail;
import tn.esprit.pharmflow.claimsreturnsservice.entity.*;
import tn.esprit.pharmflow.claimsreturnsservice.event.ClaimsEvent;
import tn.esprit.pharmflow.claimsreturnsservice.exception.*;
import tn.esprit.pharmflow.claimsreturnsservice.repository.LigneReclamationRepository;
import tn.esprit.pharmflow.claimsreturnsservice.repository.ReclamationRepository;
import tn.esprit.pharmflow.claimsreturnsservice.security.AccessGuard;
import tn.esprit.pharmflow.claimsreturnsservice.security.CurrentUser;
import tn.esprit.pharmflow.claimsreturnsservice.security.CurrentUserProvider;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static tn.esprit.pharmflow.claimsreturnsservice.service.Fixtures.*;

@ExtendWith(MockitoExtension.class)
class ReclamationServiceTest {

    @Mock ReclamationRepository reclamationRepository;
    @Mock LigneReclamationRepository ligneRepository;
    @Mock OrderGateway orderGateway;
    @Mock DeliveryGateway deliveryGateway;
    @Mock InventoryGateway inventoryGateway;
    @Mock SupplierGateway supplierGateway;
    @Mock IssueService issueService;
    @Mock CurrentUserProvider currentUserProvider;
    @Mock ApplicationEventPublisher events;

    ReclamationService service;

    @BeforeEach
    void setUp() {
        service = build(clock());
    }

    private ReclamationService build(Clock clock) {
        return new ReclamationService(reclamationRepository, ligneRepository, orderGateway, deliveryGateway,
                inventoryGateway, supplierGateway, issueService, new AccessGuard(currentUserProvider),
                properties(), events, clock);
    }

    private void connecte(CurrentUser user) {
        when(currentUserProvider.current()).thenReturn(user);
    }

    private CommandeDto commande(UUID pharmacieId) {
        return new CommandeDto(COMMANDE_ID, pharmacieId, FOURNISSEUR_ID, "LIVREE", RECEPTION.minusDays(3),
                List.of(new LigneCommandeDto(ligneCommandeId(1), MEDICAMENT_ID, "Doliprane", 10, PRIX)));
    }

    private FournisseurVerificationDto fournisseur(String statut) {
        return new FournisseurVerificationDto(FOURNISSEUR_ID, "MedSupply", statut);
    }

    // ================================================================ UC1
    @Nested
    class Creation {

        private final Requests.CreerReclamation request = new Requests.CreerReclamation(COMMANDE_ID, "Damaged", null);

        @Test
        void createsDraftWithReferenceAndHistory() {
            connecte(PHARMACIEN);
            when(orderGateway.getCommande(COMMANDE_ID)).thenReturn(commande(PHARMACIE_ID));
            when(deliveryGateway.getLivraisonParCommande(COMMANDE_ID))
                    .thenReturn(new LivraisonDto("LIV-1", COMMANDE_ID, "LIVREE", RECEPTION));
            when(reclamationRepository.countByReferenceStartingWith("REC-2026-")).thenReturn(4L);
            when(reclamationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

            ReclamationDetail detail = service.creer(request);

            assertThat(detail.reference()).isEqualTo("REC-2026-0005");
            assertThat(detail.statut()).isEqualTo(StatutReclamation.BROUILLON);
            assertThat(detail.fournisseurId()).isEqualTo(FOURNISSEUR_ID);
            assertThat(detail.livraisonId()).isEqualTo("LIV-1");
            assertThat(detail.dateReception()).isEqualTo(RECEPTION);
            assertThat(detail.historique()).hasSize(1);
        }

        @Test
        void unknownOrder_propagatesRemote404() {
            connecte(PHARMACIEN);
            when(orderGateway.getCommande(COMMANDE_ID)).thenThrow(new CommandeIntrouvableException("not found"));

            assertThatThrownBy(() -> service.creer(request)).isInstanceOf(CommandeIntrouvableException.class);
        }

        @Test
        void orderOfAnotherPharmacy_isForbidden() {
            connecte(PHARMACIEN);
            when(orderGateway.getCommande(COMMANDE_ID)).thenReturn(commande(uuid(99)));

            assertThatThrownBy(() -> service.creer(request)).isInstanceOf(AccesRefuseException.class);
        }

        @Test
        void cannotClaimBeforeReception() {
            connecte(PHARMACIEN);
            when(orderGateway.getCommande(COMMANDE_ID)).thenReturn(commande(PHARMACIE_ID));
            when(deliveryGateway.getLivraisonParCommande(COMMANDE_ID))
                    .thenReturn(new LivraisonDto("LIV-1", COMMANDE_ID, "EN_COURS", null));

            assertThatThrownBy(() -> service.creer(request))
                    .isInstanceOf(RegleMetierException.class)
                    .hasMessageContaining("before reception");
        }

        @Test
        void onlyOneOpenClaimPerOrder() {
            connecte(PHARMACIEN);
            when(orderGateway.getCommande(COMMANDE_ID)).thenReturn(commande(PHARMACIE_ID));
            when(deliveryGateway.getLivraisonParCommande(COMMANDE_ID))
                    .thenReturn(new LivraisonDto("LIV-1", COMMANDE_ID, "LIVREE", RECEPTION));
            when(reclamationRepository.existsByCommandeIdAndStatutNotIn(eq(COMMANDE_ID), any())).thenReturn(true);

            assertThatThrownBy(() -> service.creer(request))
                    .isInstanceOf(RegleMetierException.class)
                    .hasMessageContaining("open claim already exists");
            verify(reclamationRepository, never()).save(any());
        }

        @Test
        void supplierCannotCreate() {
            connecte(FOURNISSEUR);

            assertThatThrownBy(() -> service.creer(request)).isInstanceOf(AccesRefuseException.class);
            verifyNoInteractions(orderGateway);
        }
    }

    // ================================================================ UC2
    @Nested
    class Lignes {

        private final Requests.AjouterLigne request =
                new Requests.AjouterLigne(ligneCommandeId(1), "LOT-A", TypeLigne.ENDOMMAGE, 4);

        @Test
        void copiesPriceAndMedicineFromOrder_andSetsDefaultOutcome() {
            Reclamation r = reclamation(StatutReclamation.BROUILLON);
            connecte(PHARMACIEN);
            when(reclamationRepository.getOrThrow(RECLAMATION_ID)).thenReturn(r);
            when(orderGateway.getCommande(COMMANDE_ID)).thenReturn(commande(PHARMACIE_ID));
            when(ligneRepository.quantiteDejaReclamee(ligneCommandeId(1))).thenReturn(6);
            when(inventoryGateway.getLot("LOT-A"))
                    .thenReturn(new LotDto(uuid(40), "LOT-A", LocalDate.of(2027, 1, 1), 100, "DISPONIBLE"));

            service.ajouterLigne(RECLAMATION_ID, request);

            LigneReclamation ligne = r.getLignes().get(0);
            assertThat(ligne.getPrixUnitaire()).isEqualByComparingTo(PRIX);
            assertThat(ligne.getMedicamentId()).isEqualTo(MEDICAMENT_ID);
            assertThat(ligne.getDateExpirationLot()).isEqualTo(LocalDate.of(2027, 1, 1));
            assertThat(ligne.getIssue()).isEqualTo(Issue.RETOUR_REMPLACEMENT);
        }

        @Test
        void quantityCap_acrossAllNonCancelledClaims() {
            Reclamation r = reclamation(StatutReclamation.BROUILLON);
            connecte(PHARMACIEN);
            when(reclamationRepository.getOrThrow(RECLAMATION_ID)).thenReturn(r);
            when(orderGateway.getCommande(COMMANDE_ID)).thenReturn(commande(PHARMACIE_ID));
            when(ligneRepository.quantiteDejaReclamee(ligneCommandeId(1))).thenReturn(7); // 7 + 4 > 10 ordered

            assertThatThrownBy(() -> service.ajouterLigne(RECLAMATION_ID, request))
                    .isInstanceOf(RegleMetierException.class)
                    .hasMessageContaining("Quantity cap exceeded");
            verifyNoInteractions(inventoryGateway);
        }

        @Test
        void lineMustReferenceAnOrderLine() {
            Reclamation r = reclamation(StatutReclamation.BROUILLON);
            connecte(PHARMACIEN);
            when(reclamationRepository.getOrThrow(RECLAMATION_ID)).thenReturn(r);
            when(orderGateway.getCommande(COMMANDE_ID)).thenReturn(commande(PHARMACIE_ID));

            assertThatThrownBy(() -> service.ajouterLigne(RECLAMATION_ID,
                    new Requests.AjouterLigne(uuid(9999), "LOT-A", TypeLigne.MANQUANT, 1)))
                    .isInstanceOf(RegleMetierException.class)
                    .hasMessageContaining("does not belong to order");
        }

        @Test
        void onlyInDraft() {
            Reclamation r = reclamation(StatutReclamation.SOUMISE);
            connecte(PHARMACIEN);
            when(reclamationRepository.getOrThrow(RECLAMATION_ID)).thenReturn(r);

            assertThatThrownBy(() -> service.ajouterLigne(RECLAMATION_ID, request))
                    .isInstanceOf(TransitionIllegaleException.class);
        }

        @Test
        void otherPharmacyCannotTouchTheClaim() {
            Reclamation r = reclamation(StatutReclamation.BROUILLON);
            connecte(AUTRE_PHARMACIEN);
            when(reclamationRepository.getOrThrow(RECLAMATION_ID)).thenReturn(r);

            assertThatThrownBy(() -> service.ajouterLigne(RECLAMATION_ID, request))
                    .isInstanceOf(AccesRefuseException.class);
        }
    }

    // ================================================================ UC3
    @Nested
    class Soumission {

        @Test
        void setsSupplierDeadline_andPublishesEvent() {
            Reclamation r = reclamation(StatutReclamation.BROUILLON);
            ligne(r, 1, TypeLigne.ENDOMMAGE, 3);
            connecte(PHARMACIEN);
            when(reclamationRepository.getOrThrow(RECLAMATION_ID)).thenReturn(r);
            when(supplierGateway.verifierFournisseur(FOURNISSEUR_ID)).thenReturn(fournisseur("ACTIF"));

            service.soumettre(RECLAMATION_ID);

            assertThat(r.getStatut()).isEqualTo(StatutReclamation.SOUMISE);
            assertThat(r.getDateLimiteReponseFournisseur()).isEqualTo(NOW.plusHours(48));
            verify(events).publishEvent(any(ClaimsEvent.ReclamationSoumise.class));
            verifyNoInteractions(issueService);
        }

        @Test
        void needsAtLeastOneLine() {
            Reclamation r = reclamation(StatutReclamation.BROUILLON);
            connecte(PHARMACIEN);
            when(reclamationRepository.getOrThrow(RECLAMATION_ID)).thenReturn(r);

            assertThatThrownBy(() -> service.soumettre(RECLAMATION_ID)).hasMessageContaining("at least one line");
        }

        @Test
        void deadline_7DaysAfterReception() {
            service = build(clockAt(RECEPTION.plusDays(7).plusMinutes(1)));
            Reclamation r = reclamation(StatutReclamation.BROUILLON);
            ligne(r, 1, TypeLigne.ENDOMMAGE, 3);
            connecte(PHARMACIEN);
            when(reclamationRepository.getOrThrow(RECLAMATION_ID)).thenReturn(r);

            assertThatThrownBy(() -> service.soumettre(RECLAMATION_ID))
                    .isInstanceOf(RegleMetierException.class)
                    .hasMessageContaining("deadline exceeded");
            verifyNoInteractions(supplierGateway);
        }

        @Test
        void lotRecallOnlyClaim_hasNoDeadline() {
            service = build(clockAt(RECEPTION.plusDays(60)));
            Reclamation r = reclamation(StatutReclamation.BROUILLON);
            ligne(r, 1, TypeLigne.RAPPEL_LOT, 3);
            connecte(PHARMACIEN);
            when(reclamationRepository.getOrThrow(RECLAMATION_ID)).thenReturn(r);
            when(supplierGateway.verifierFournisseur(FOURNISSEUR_ID)).thenReturn(fournisseur("ACTIF"));

            service.soumettre(RECLAMATION_ID);

            assertThat(r.getDateSoumission()).isNotNull();
        }

        @Test
        void inactiveSupplier_isRefused() {
            Reclamation r = reclamation(StatutReclamation.BROUILLON);
            ligne(r, 1, TypeLigne.ENDOMMAGE, 3);
            connecte(PHARMACIEN);
            when(reclamationRepository.getOrThrow(RECLAMATION_ID)).thenReturn(r);
            when(supplierGateway.verifierFournisseur(FOURNISSEUR_ID)).thenReturn(fournisseur("SUSPENDU"));

            assertThatThrownBy(() -> service.soumettre(RECLAMATION_ID)).hasMessageContaining("not active");
        }

        @Test
        void supplierDown_submissionFailsWith503_neverSilentlyAccepted() {
            Reclamation r = reclamation(StatutReclamation.BROUILLON);
            ligne(r, 1, TypeLigne.ENDOMMAGE, 3);
            connecte(PHARMACIEN);
            when(reclamationRepository.getOrThrow(RECLAMATION_ID)).thenReturn(r);
            when(supplierGateway.verifierFournisseur(FOURNISSEUR_ID))
                    .thenThrow(new ServiceIndisponibleException("supplier-service unavailable"));

            assertThatThrownBy(() -> service.soumettre(RECLAMATION_ID)).isInstanceOf(ServiceIndisponibleException.class);
            assertThat(r.getStatut()).isEqualTo(StatutReclamation.BROUILLON);
        }

        @Test
        void autoAcceptance_lotRecallAndNearExpiry_goStraightToAccepted() {
            Reclamation r = reclamation(StatutReclamation.BROUILLON);
            ligne(r, 1, TypeLigne.RAPPEL_LOT, 3);
            LigneReclamation peremption = ligne(r, 2, TypeLigne.PEREMPTION_PROCHE, 2);
            peremption.setDateExpirationLot(RECEPTION.toLocalDate().plusMonths(2)); // < 3 months
            connecte(PHARMACIEN);
            when(reclamationRepository.getOrThrow(RECLAMATION_ID)).thenReturn(r);
            when(supplierGateway.verifierFournisseur(FOURNISSEUR_ID)).thenReturn(fournisseur("ACTIF"));

            service.soumettre(RECLAMATION_ID);

            assertThat(r.getLignes()).allSatisfy(l -> {
                assertThat(l.isAcceptationAutomatique()).isTrue();
                assertThat(l.getQuantiteAcceptee()).isEqualTo(l.getQuantiteReclamee());
            });
            assertThat(r.getStatut()).isEqualTo(StatutReclamation.ACCEPTEE);
            assertThat(r.getDecisions()).singleElement()
                    .satisfies(d -> assertThat(d.getRoleDecideur()).isEqualTo(CurrentUser.SYSTEME));
            verify(issueService).executerDecisionFinale(r);
        }

        @Test
        void nearExpiry_beyondThreshold_isNotAutoAccepted() {
            Reclamation r = reclamation(StatutReclamation.BROUILLON);
            ligne(r, 1, TypeLigne.RAPPEL_LOT, 3);
            LigneReclamation peremption = ligne(r, 2, TypeLigne.PEREMPTION_PROCHE, 2);
            peremption.setDateExpirationLot(RECEPTION.toLocalDate().plusMonths(5));
            connecte(PHARMACIEN);
            when(reclamationRepository.getOrThrow(RECLAMATION_ID)).thenReturn(r);
            when(supplierGateway.verifierFournisseur(FOURNISSEUR_ID)).thenReturn(fournisseur("ACTIF"));

            service.soumettre(RECLAMATION_ID);

            assertThat(peremption.isAcceptationAutomatique()).isFalse();
            assertThat(peremption.getStatutLigne()).isEqualTo(StatutLigne.EN_ATTENTE);
            assertThat(r.getStatut()).isEqualTo(StatutReclamation.SOUMISE);
            verifyNoInteractions(issueService);
        }
    }

    // ================================================================ cancel
    @Test
    void cancel_onlyBeforeSupplierStarts() {
        Reclamation r = reclamation(StatutReclamation.EN_COURS);
        connecte(PHARMACIEN);
        when(reclamationRepository.getOrThrow(RECLAMATION_ID)).thenReturn(r);

        assertThatThrownBy(() -> service.annuler(RECLAMATION_ID)).isInstanceOf(TransitionIllegaleException.class);
    }

    // ================================================================ UC6
    @Nested
    class Contestation {

        private final Requests.Contestation request = new Requests.Contestation("Photos prove the damage");

        private Reclamation decidee(StatutReclamation statut) {
            Reclamation r = reclamation(statut);
            r.setDateDecisionFournisseur(NOW.minusDays(1));
            return r;
        }

        @Test
        void contestGoesToDispute() {
            Reclamation r = decidee(StatutReclamation.PARTIELLEMENT_ACCEPTEE);
            connecte(PHARMACIEN);
            when(reclamationRepository.getOrThrow(RECLAMATION_ID)).thenReturn(r);

            service.contester(RECLAMATION_ID, request);

            assertThat(r.getStatut()).isEqualTo(StatutReclamation.EN_LITIGE);
            assertThat(r.isContestee()).isTrue();
            verify(events).publishEvent(any(ClaimsEvent.ReclamationEnLitige.class));
        }

        @Test
        void onlyOnce() {
            Reclamation r = decidee(StatutReclamation.REFUSEE);
            r.setContestee(true);
            connecte(PHARMACIEN);
            when(reclamationRepository.getOrThrow(RECLAMATION_ID)).thenReturn(r);

            assertThatThrownBy(() -> service.contester(RECLAMATION_ID, request))
                    .hasMessageContaining("can no longer be contested");
        }

        @Test
        void adminDecisionCannotBeContested() {
            Reclamation r = decidee(StatutReclamation.PARTIELLEMENT_ACCEPTEE);
            r.setDecisionFinale(true);
            connecte(PHARMACIEN);
            when(reclamationRepository.getOrThrow(RECLAMATION_ID)).thenReturn(r);

            assertThatThrownBy(() -> service.contester(RECLAMATION_ID, request))
                    .isInstanceOf(RegleMetierException.class);
        }

        @Test
        void within3DaysOfTheDecision() {
            Reclamation r = reclamation(StatutReclamation.REFUSEE);
            r.setDateDecisionFournisseur(NOW.minusDays(3).minusMinutes(1));
            connecte(PHARMACIEN);
            when(reclamationRepository.getOrThrow(RECLAMATION_ID)).thenReturn(r);

            assertThatThrownBy(() -> service.contester(RECLAMATION_ID, request))
                    .hasMessageContaining("Contest deadline exceeded");
        }

        @Test
        void notFromAccepted() {
            Reclamation r = decidee(StatutReclamation.ACCEPTEE);
            connecte(PHARMACIEN);
            when(reclamationRepository.getOrThrow(RECLAMATION_ID)).thenReturn(r);

            assertThatThrownBy(() -> service.contester(RECLAMATION_ID, request))
                    .isInstanceOf(TransitionIllegaleException.class);
        }
    }

    // ================================================================ UC8
    @Test
    void missingProduct_cannotHaveAReturnOutcome() {
        Reclamation r = reclamation(StatutReclamation.BROUILLON);
        ligne(r, 1, TypeLigne.MANQUANT, 2);
        connecte(PHARMACIEN);
        when(reclamationRepository.getOrThrow(RECLAMATION_ID)).thenReturn(r);

        assertThatThrownBy(() -> service.changerIssue(RECLAMATION_ID, ligneId(1),
                new Requests.ChangerIssue(Issue.RETOUR_AVOIR)))
                .hasMessageContaining("not allowed");
    }

    @Test
    void outcomeCanBeChangedBeforeExecution() {
        Reclamation r = reclamation(StatutReclamation.EN_COURS);
        LigneReclamation l = ligne(r, 1, TypeLigne.MANQUANT, 2);
        connecte(PHARMACIEN);
        when(reclamationRepository.getOrThrow(RECLAMATION_ID)).thenReturn(r);

        service.changerIssue(RECLAMATION_ID, ligneId(1), new Requests.ChangerIssue(Issue.AVOIR));

        assertThat(l.getIssue()).isEqualTo(Issue.AVOIR);
    }
}

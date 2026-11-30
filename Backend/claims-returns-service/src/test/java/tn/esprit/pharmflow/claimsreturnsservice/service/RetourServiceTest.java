package tn.esprit.pharmflow.claimsreturnsservice.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import tn.esprit.pharmflow.claimsreturnsservice.dto.Requests;
import tn.esprit.pharmflow.claimsreturnsservice.dto.Requests.LigneRecue;
import tn.esprit.pharmflow.claimsreturnsservice.entity.*;
import tn.esprit.pharmflow.claimsreturnsservice.event.ClaimsEvent;
import tn.esprit.pharmflow.claimsreturnsservice.exception.AccesRefuseException;
import tn.esprit.pharmflow.claimsreturnsservice.exception.RegleMetierException;
import tn.esprit.pharmflow.claimsreturnsservice.repository.AutorisationRetourRepository;
import tn.esprit.pharmflow.claimsreturnsservice.security.AccessGuard;
import tn.esprit.pharmflow.claimsreturnsservice.security.CurrentUser;
import tn.esprit.pharmflow.claimsreturnsservice.security.CurrentUserProvider;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static tn.esprit.pharmflow.claimsreturnsservice.service.Fixtures.*;

@ExtendWith(MockitoExtension.class)
class RetourServiceTest {

    static final UUID AUTORISATION_ID = uuid(50);
    static final UUID LR1 = uuid(51);
    static final UUID LR2 = uuid(52);

    @Mock AutorisationRetourRepository autorisationRetourRepository;
    @Mock CurrentUserProvider currentUserProvider;
    @Mock ApplicationEventPublisher events;

    RetourService service;
    Reclamation r;

    @BeforeEach
    void setUp() {
        service = new RetourService(autorisationRetourRepository, new ClotureService(events, clock()),
                new AccessGuard(currentUserProvider), events, clock());
        r = reclamation(StatutReclamation.ACCEPTEE);
        r.setDecisionFinale(true);
    }

    private void connecte(CurrentUser user) {
        when(currentUserProvider.current()).thenReturn(user);
    }

    /**
     * Return authorization with two RETOUR_AVOIR lines of 5 and 2 accepted units, each with a pending credit.
     */
    private AutorisationRetour autorisation(TypeLigne type1, StatutRetour statut) {
        AutorisationRetour a = new AutorisationRetour();
        a.setId(AUTORISATION_ID);
        a.setReference("RET-2026-0001");
        a.setReclamation(r);
        a.setModeRetour(ModeRetour.ENLEVEMENT_PROCHAINE_LIVRAISON);
        a.setStatut(statut);
        a.setDateLimite(NOW.toLocalDate().minusDays(1));
        ajouterLigne(a, LR1, ligneAcceptee(r, 1, type1, 5, 5, Issue.RETOUR_AVOIR));
        ajouterLigne(a, LR2, ligneAcceptee(r, 2, TypeLigne.ENDOMMAGE, 2, 2, Issue.RETOUR_AVOIR));
        r.setAutorisationRetour(a);
        lenient().when(autorisationRetourRepository.getOrThrow(AUTORISATION_ID)).thenReturn(a);
        return a;
    }

    private void ajouterLigne(AutorisationRetour a, UUID id, LigneReclamation ligne) {
        Avoir avoir = new Avoir();
        avoir.setLigne(ligne);
        avoir.setMontant(ligne.montant(ligne.getQuantiteAcceptee()));
        ligne.setAvoir(avoir);
        r.ajouterAvoir(avoir);
        LigneRetour lr = new LigneRetour();
        lr.setId(id);
        lr.setLigneReclamation(ligne);
        lr.setQuantiteAutorisee(ligne.getQuantiteAcceptee());
        ligne.setLigneRetour(lr);
        a.ajouterLigne(lr);
    }

    private Requests.ReceptionRetour reception(int q1, int q2) {
        return new Requests.ReceptionRetour(List.of(new LigneRecue(LR1, q1), new LigneRecue(LR2, q2)));
    }

    @Test
    void handOver_publishesRetourExpedie() {
        AutorisationRetour a = autorisation(TypeLigne.ENDOMMAGE, StatutRetour.RETOUR_ACCEPTE);
        connecte(PHARMACIEN);

        service.remettre(AUTORISATION_ID);

        assertThat(a.getStatut()).isEqualTo(StatutRetour.REMIS_AU_LIVREUR);
        verify(events).publishEvent(any(ClaimsEvent.RetourExpedie.class));
    }

    @Test
    void handOver_onlyByTheOwningPharmacy() {
        autorisation(TypeLigne.ENDOMMAGE, StatutRetour.RETOUR_ACCEPTE);
        connecte(AUTRE_PHARMACIEN);

        assertThatThrownBy(() -> service.remettre(AUTORISATION_ID)).isInstanceOf(AccesRefuseException.class);
    }

    @Test
    void creditIsIssuedOnReceivedQuantityOnly_nonCompliant() {
        AutorisationRetour a = autorisation(TypeLigne.ENDOMMAGE, StatutRetour.REMIS_AU_LIVREUR);
        connecte(FOURNISSEUR);

        service.receptionner(AUTORISATION_ID, reception(3, 2));

        assertThat(a.getStatut()).isEqualTo(StatutRetour.VERIFIE_NON_CONFORME);
        Avoir avoir = r.ligne(ligneId(1)).getAvoir();
        assertThat(avoir.getStatut()).isEqualTo(StatutAvoir.EMIS);
        assertThat(avoir.getMontant()).isEqualByComparingTo(new BigDecimal("7.500")); // 3 x 2.500, not 5
        assertThat(r.getStatut()).isEqualTo(StatutReclamation.CLOTUREE);
    }

    @Test
    void fullReception_isCompliant() {
        AutorisationRetour a = autorisation(TypeLigne.ENDOMMAGE, StatutRetour.REMIS_AU_LIVREUR);
        connecte(FOURNISSEUR);

        service.receptionner(AUTORISATION_ID, reception(5, 2));

        assertThat(a.getStatut()).isEqualTo(StatutRetour.VERIFIE_CONFORME);
    }

    @Test
    void cannotReceiveMoreThanAuthorized() {
        autorisation(TypeLigne.ENDOMMAGE, StatutRetour.REMIS_AU_LIVREUR);
        connecte(FOURNISSEUR);

        assertThatThrownBy(() -> service.receptionner(AUTORISATION_ID, reception(6, 2)))
                .isInstanceOf(RegleMetierException.class)
                .hasMessageContaining("exceeds the authorized quantity");
    }

    @Test
    void everyShippedLineMustBeCounted() {
        autorisation(TypeLigne.ENDOMMAGE, StatutRetour.REMIS_AU_LIVREUR);
        connecte(FOURNISSEUR);

        assertThatThrownBy(() -> service.receptionner(AUTORISATION_ID,
                new Requests.ReceptionRetour(List.of(new LigneRecue(LR1, 5)))))
                .hasMessageContaining("must be counted");
    }

    @Test
    void cannotReceiveBeforeHandOver() {
        autorisation(TypeLigne.ENDOMMAGE, StatutRetour.RETOUR_ACCEPTE);
        connecte(FOURNISSEUR);

        assertThatThrownBy(() -> service.receptionner(AUTORISATION_ID, reception(5, 2)))
                .hasMessageContaining("expected REMIS_AU_LIVREUR");
    }

    @Test
    void destruction_onlyForExpiryOrRecall() {
        autorisation(TypeLigne.ENDOMMAGE, StatutRetour.RETOUR_ACCEPTE);
        connecte(PHARMACIEN);

        assertThatThrownBy(() -> service.detruire(AUTORISATION_ID, new Requests.Destruction(LR1, "CERT-1")))
                .hasMessageContaining("only allowed for PEREMPTION_PROCHE and RAPPEL_LOT");
    }

    @Test
    void destruction_issuesFullCredit_andLineIsNoLongerShipped() {
        AutorisationRetour a = autorisation(TypeLigne.RAPPEL_LOT, StatutRetour.RETOUR_ACCEPTE);
        connecte(PHARMACIEN);

        service.detruire(AUTORISATION_ID, new Requests.Destruction(LR1, "CERT-1"));

        LigneRetour detruite = a.ligne(LR1);
        assertThat(detruite.isDetruite()).isTrue();
        assertThat(r.ligne(ligneId(1)).getAvoir().getMontant()).isEqualByComparingTo(new BigDecimal("12.500"));
        assertThat(r.ligne(ligneId(1)).getAvoir().getStatut()).isEqualTo(StatutAvoir.EMIS);
        assertThat(a.lignesAExpedier()).extracting(LigneRetour::getId).containsExactly(LR2);
        assertThat(a.getStatut()).isEqualTo(StatutRetour.RETOUR_ACCEPTE); // line 2 still has to travel
        assertThat(r.getStatut()).isEqualTo(StatutReclamation.ACCEPTEE);
    }

    @Test
    void overdueReturns_flaggedOnce() {
        AutorisationRetour a = autorisation(TypeLigne.ENDOMMAGE, StatutRetour.RETOUR_ACCEPTE);
        when(autorisationRetourRepository.findByStatutAndEnRetardFalseAndDateLimiteBefore(any(), any()))
                .thenReturn(List.of(a));

        service.signalerRetoursEnRetard();

        assertThat(a.isEnRetard()).isTrue();
        verify(events).publishEvent(any(ClaimsEvent.RetourEnRetard.class));
    }
}

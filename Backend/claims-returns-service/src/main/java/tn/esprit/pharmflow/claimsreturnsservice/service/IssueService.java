package tn.esprit.pharmflow.claimsreturnsservice.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.pharmflow.claimsreturnsservice.client.OrderGateway;
import tn.esprit.pharmflow.claimsreturnsservice.client.OrderGateway.ResultatRemplacement;
import tn.esprit.pharmflow.claimsreturnsservice.client.dto.CommandeRemplacementRequest;
import tn.esprit.pharmflow.claimsreturnsservice.client.dto.CommandeRemplacementRequest.LigneRemplacement;
import tn.esprit.pharmflow.claimsreturnsservice.config.ClaimsProperties;
import tn.esprit.pharmflow.claimsreturnsservice.entity.*;
import tn.esprit.pharmflow.claimsreturnsservice.event.ClaimsEvent;
import tn.esprit.pharmflow.claimsreturnsservice.exception.ConflitDistantException;
import tn.esprit.pharmflow.claimsreturnsservice.repository.AutorisationRetourRepository;
import tn.esprit.pharmflow.claimsreturnsservice.repository.RemplacementDemandeRepository;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * UC8: executes the outcomes of the accepted lines once the decision is final
 * (credit notes, return authorization, replacement order through Feign).
 */
@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class IssueService {

    private final OrderGateway orderGateway;
    private final AutorisationRetourRepository autorisationRetourRepository;
    private final RemplacementDemandeRepository remplacementRepository;
    private final ClotureService clotureService;
    private final ClaimsProperties properties;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    public void executerDecisionFinale(Reclamation r) {
        r.setDecisionFinale(true);
        List<LigneReclamation> acceptees = r.getLignes().stream().filter(LigneReclamation::estAcceptee).toList();
        acceptees.forEach(l -> l.setStatutIssue(StatutIssue.EN_COURS));
        acceptees.stream().filter(l -> l.getIssue().avecAvoir()).forEach(l -> creerAvoir(r, l));

        List<LigneReclamation> aRetourner = acceptees.stream().filter(l -> l.getIssue().avecRetour()).toList();
        if (!aRetourner.isEmpty()) {
            creerAutorisationRetour(r, aRetourner);
        }
        if (acceptees.stream().anyMatch(l -> l.getIssue().avecRemplacement())) {
            RemplacementDemande demande = new RemplacementDemande();
            r.ajouterRemplacement(demande);
            remplacementRepository.save(demande);
            tenterRemplacement(demande);
        }
        clotureService.cloturerSiTermine(r);
    }

    // ---------------------------------------------------------------- credit notes

    /** Amount = accepted quantity x unit price from Order. With a return, it waits for the supplier's count. */
    private void creerAvoir(Reclamation r, LigneReclamation ligne) {
        Avoir avoir = new Avoir();
        avoir.setLigne(ligne);
        avoir.setMontant(ligne.montant(ligne.getQuantiteAcceptee()));
        if (!ligne.getIssue().avecRetour()) {
            avoir.emettre(avoir.getMontant(), LocalDateTime.now(clock));
        }
        ligne.setAvoir(avoir);
        r.ajouterAvoir(avoir);
    }

    // ---------------------------------------------------------------- return authorization

    private void creerAutorisationRetour(Reclamation r, List<LigneReclamation> lignes) {
        AutorisationRetour autorisation = new AutorisationRetour();
        autorisation.setReclamation(r);
        autorisation.setReference(r.getReference().replaceFirst("^REC", "RET"));
        // With a replacement, the driver takes the bad boxes back on the same trip.
        autorisation.setModeRetour(lignes.stream().anyMatch(l -> l.getIssue().avecRemplacement())
                ? ModeRetour.ECHANGE_AVEC_REMPLACEMENT
                : ModeRetour.ENLEVEMENT_PROCHAINE_LIVRAISON);
        autorisation.setDateAcceptation(LocalDateTime.now(clock));
        autorisation.setDateLimite(LocalDate.now(clock).plusDays(properties.delaiRemiseRetourJours()));
        for (LigneReclamation ligne : lignes) {
            LigneRetour ligneRetour = new LigneRetour();
            ligneRetour.setLigneReclamation(ligne);
            ligneRetour.setQuantiteAutorisee(ligne.getQuantiteAcceptee());
            autorisation.ajouterLigne(ligneRetour);
            ligne.setLigneRetour(ligneRetour);
        }
        r.setAutorisationRetour(autorisation);
        autorisationRetourRepository.save(autorisation);
        events.publishEvent(ClaimsEvent.RetourAccepte.of(autorisation));
    }

    // ---------------------------------------------------------------- replacement (Feign POST)

    /**
     * One attempt to create the replacement order. Never rolls back the decision:
     * Order down -> stays EN_ATTENTE (retried by the scheduler), Order 409 -> switch to a credit note.
     */
    public void tenterRemplacement(RemplacementDemande demande) {
        Reclamation r = demande.getReclamation();
        demande.setNombreTentatives(demande.getNombreTentatives() + 1);
        try {
            ResultatRemplacement resultat = orderGateway.creerCommandeRemplacement(requeteRemplacement(r));
            if (resultat.estCree()) {
                demande.setStatut(StatutRemplacement.CREEE);
                demande.setCommandeRemplacementId(resultat.commandeId());
                demande.setDerniereErreur(null);
                clotureService.cloturerSiTermine(r);
            } else {
                enregistrerEchecTemporaire(demande, resultat.erreur());
            }
        } catch (ConflitDistantException e) {
            echecDefinitif(demande, "Supplier stock unavailable: credit note issued instead");
            basculerVersAvoir(r);
        }
    }

    /** reclamationId is the idempotency key: retrying never creates a second order. */
    private CommandeRemplacementRequest requeteRemplacement(Reclamation r) {
        List<LigneRemplacement> lignes = r.getLignes().stream()
                .filter(l -> l.estAcceptee() && l.getIssue().avecRemplacement())
                .map(l -> new LigneRemplacement(l.getMedicamentId(), l.getQuantiteAcceptee()))
                .toList();
        return new CommandeRemplacementRequest(r.getId(), r.getPharmacieId(), r.getFournisseurId(), lignes);
    }

    private void enregistrerEchecTemporaire(RemplacementDemande demande, String erreur) {
        demande.setDerniereErreur(erreur);
        if (demande.getNombreTentatives() >= properties.remplacement().maxTentatives()) {
            echecDefinitif(demande, "Order service unreachable after " + demande.getNombreTentatives()
                    + " attempts: " + erreur);
        }
    }

    private void echecDefinitif(RemplacementDemande demande, String raison) {
        demande.setStatut(StatutRemplacement.ECHEC_DEFINITIF);
        demande.setDerniereErreur(raison);
        log.warn("Replacement for claim {} failed definitively: {}", demande.getReclamation().getReference(), raison);
        events.publishEvent(ClaimsEvent.RemplacementEchec.of(demande.getReclamation(),
                demande.getNombreTentatives(), raison));
    }

    private void basculerVersAvoir(Reclamation r) {
        r.getLignes().stream()
                .filter(l -> l.estAcceptee() && l.getIssue().avecRemplacement())
                .forEach(l -> {
                    l.setIssue(l.getIssue().versionAvoir());
                    creerAvoir(r, l);
                });
        AutorisationRetour autorisation = r.getAutorisationRetour();
        if (autorisation != null && autorisation.getModeRetour() == ModeRetour.ECHANGE_AVEC_REMPLACEMENT) {
            autorisation.setModeRetour(ModeRetour.ENLEVEMENT_PROCHAINE_LIVRAISON);
        }
        clotureService.cloturerSiTermine(r);
    }

    /** Scheduler entry point. */
    public int relancerRemplacementsEnAttente() {
        List<RemplacementDemande> enAttente = remplacementRepository.findByStatut(StatutRemplacement.EN_ATTENTE);
        enAttente.forEach(this::tenterRemplacement);
        return enAttente.size();
    }

    /** UC10: Delivery tells us an order was received; record it if it is one of our replacement orders. */
    public void enregistrerLivraisonRemplacement(UUID commandeId, LocalDateTime dateReception) {
        remplacementRepository.findByCommandeRemplacementId(commandeId)
                .filter(d -> d.getDateLivraisonRemplacement() == null)
                .ifPresent(d -> d.setDateLivraisonRemplacement(
                        dateReception != null ? dateReception : LocalDateTime.now(clock)));
    }
}

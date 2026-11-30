package tn.esprit.pharmflow.claimsreturnsservice.service;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.pharmflow.claimsreturnsservice.client.DeliveryGateway;
import tn.esprit.pharmflow.claimsreturnsservice.client.InventoryGateway;
import tn.esprit.pharmflow.claimsreturnsservice.client.OrderGateway;
import tn.esprit.pharmflow.claimsreturnsservice.client.SupplierGateway;
import tn.esprit.pharmflow.claimsreturnsservice.client.dto.CommandeDto;
import tn.esprit.pharmflow.claimsreturnsservice.client.dto.LigneCommandeDto;
import tn.esprit.pharmflow.claimsreturnsservice.client.dto.LivraisonDto;
import tn.esprit.pharmflow.claimsreturnsservice.client.dto.LotDto;
import tn.esprit.pharmflow.claimsreturnsservice.config.ClaimsProperties;
import tn.esprit.pharmflow.claimsreturnsservice.dto.DtoMapper;
import tn.esprit.pharmflow.claimsreturnsservice.dto.Requests;
import tn.esprit.pharmflow.claimsreturnsservice.dto.Responses.ReclamationDetail;
import tn.esprit.pharmflow.claimsreturnsservice.entity.*;
import tn.esprit.pharmflow.claimsreturnsservice.event.ClaimsEvent;
import tn.esprit.pharmflow.claimsreturnsservice.exception.AccesRefuseException;
import tn.esprit.pharmflow.claimsreturnsservice.exception.RegleMetierException;
import tn.esprit.pharmflow.claimsreturnsservice.repository.LigneReclamationRepository;
import tn.esprit.pharmflow.claimsreturnsservice.repository.ReclamationRepository;
import tn.esprit.pharmflow.claimsreturnsservice.security.AccessGuard;
import tn.esprit.pharmflow.claimsreturnsservice.security.CurrentUser;
import tn.esprit.pharmflow.claimsreturnsservice.security.Role;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

import static tn.esprit.pharmflow.claimsreturnsservice.entity.StatutReclamation.*;

/** Pharmacy side of a claim: UC1 create, UC2 lines, UC3 submit, cancel, UC6 contest, UC8 change outcome. */
@Service
@Transactional
@RequiredArgsConstructor
public class ReclamationService {

    private final ReclamationRepository reclamationRepository;
    private final LigneReclamationRepository ligneRepository;
    private final OrderGateway orderGateway;
    private final DeliveryGateway deliveryGateway;
    private final InventoryGateway inventoryGateway;
    private final SupplierGateway supplierGateway;
    private final IssueService issueService;
    private final AccessGuard accessGuard;
    private final ClaimsProperties properties;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    // ---------------------------------------------------------------- UC1: create

    public ReclamationDetail creer(Requests.CreerReclamation request) {
        CurrentUser user = accessGuard.exigerRole(Role.PHARMACIEN);
        CommandeDto commande = orderGateway.getCommande(request.commandeId());
        verifierCommandeDeLaPharmacie(commande, user);
        LivraisonDto livraison = deliveryGateway.getLivraisonParCommande(request.commandeId());
        verifierLivraisonReceptionnee(livraison);
        verifierAucuneReclamationOuverte(request.commandeId());

        LocalDateTime now = LocalDateTime.now(clock);
        Reclamation r = new Reclamation();
        r.setReference(nouvelleReference(now));
        r.setCommandeId(commande.id());
        r.setPharmacieId(user.pharmacieId());
        r.setFournisseurId(commande.fournisseurIdExterne());
        r.setLivraisonId(livraison.id());
        r.setDateReception(livraison.dateReception());
        r.setMotifGeneral(request.motifGeneral());
        r.setPreuveUrl(request.preuveUrl());
        r.setDateCreation(now);
        r.getHistorique().add(new HistoriqueStatut(r, null, BROUILLON, user.auteur(), "Claim created", now));
        return DtoMapper.detail(reclamationRepository.save(r));
    }

    /** REC-yyyy-nnnn, numbered per year. */
    private String nouvelleReference(LocalDateTime now) {
        String prefixe = "REC-" + now.getYear() + "-";
        return prefixe + String.format("%04d", reclamationRepository.countByReferenceStartingWith(prefixe) + 1);
    }

    private void verifierCommandeDeLaPharmacie(CommandeDto commande, CurrentUser user) {
        if (!Objects.equals(commande.pharmacieIdExterne(), user.pharmacieId())) {
            throw new AccesRefuseException("Order " + commande.id() + " does not belong to your pharmacy");
        }
    }

    private void verifierLivraisonReceptionnee(LivraisonDto livraison) {
        if (!livraison.estLivree()) {
            throw new RegleMetierException("Cannot claim before reception (delivery status: " + livraison.statut() + ")");
        }
    }

    private void verifierAucuneReclamationOuverte(UUID commandeId) {
        if (reclamationRepository.existsByCommandeIdAndStatutNotIn(commandeId, StatutReclamation.STATUTS_FERMES)) {
            throw new RegleMetierException("An open claim already exists for order " + commandeId);
        }
    }

    // ---------------------------------------------------------------- UC2: lines

    public ReclamationDetail ajouterLigne(UUID reclamationId, Requests.AjouterLigne request) {
        Reclamation r = reclamationRepository.getOrThrow(reclamationId);
        accessGuard.exigerPharmacienProprietaire(r);
        r.exigerStatut(BROUILLON);

        CommandeDto commande = orderGateway.getCommande(r.getCommandeId());
        LigneCommandeDto ligneCommande = commande.ligne(request.ligneCommandeId())
                .orElseThrow(() -> new RegleMetierException(
                        "Order line " + request.ligneCommandeId() + " does not belong to order " + r.getCommandeId()));
        verifierPlafondQuantite(ligneCommande, request.quantiteReclamee());
        LotDto lot = inventoryGateway.getLot(request.numeroLot());

        LigneReclamation ligne = new LigneReclamation();
        ligne.setLigneCommandeId(ligneCommande.id());
        ligne.setMedicamentId(ligneCommande.medicamentIdExterne());
        ligne.setPrixUnitaire(ligneCommande.prixUnitaireConvenu());
        ligne.setNumeroLot(lot.numeroLot());
        ligne.setDateExpirationLot(lot.dateExpiration());
        ligne.setType(request.type());
        ligne.setQuantiteReclamee(request.quantiteReclamee());
        ligne.setIssue(request.type().issueParDefaut());
        r.ajouterLigne(ligne);
        ligneRepository.save(ligne);
        return DtoMapper.detail(r);
    }

    /** Sum claimed on this order line across all non-cancelled claims must not exceed the ordered quantity. */
    private void verifierPlafondQuantite(LigneCommandeDto ligneCommande, int quantiteDemandee) {
        int dejaReclamee = ligneRepository.quantiteDejaReclamee(ligneCommande.id());
        if (dejaReclamee + quantiteDemandee > ligneCommande.quantiteCommandee()) {
            throw new RegleMetierException("Quantity cap exceeded on order line " + ligneCommande.id()
                    + ": ordered " + ligneCommande.quantiteCommandee() + ", already claimed " + dejaReclamee
                    + ", requested " + quantiteDemandee);
        }
    }

    public ReclamationDetail supprimerLigne(UUID reclamationId, UUID ligneId) {
        Reclamation r = reclamationRepository.getOrThrow(reclamationId);
        accessGuard.exigerPharmacienProprietaire(r);
        r.exigerStatut(BROUILLON);
        r.getLignes().remove(r.ligne(ligneId));
        return DtoMapper.detail(r);
    }

    // ---------------------------------------------------------------- UC3: submit

    public ReclamationDetail soumettre(UUID reclamationId) {
        Reclamation r = reclamationRepository.getOrThrow(reclamationId);
        CurrentUser user = accessGuard.exigerPharmacienProprietaire(r);
        r.exigerStatut(BROUILLON);
        if (r.getLignes().isEmpty()) {
            throw new RegleMetierException("A claim needs at least one line to be submitted");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        verifierDelaiReclamation(r, now);
        verifierFournisseurActif(r);

        r.setDateSoumission(now);
        r.setDateLimiteReponseFournisseur(now.plusHours(properties.delaiReponseFournisseurHeures()));
        r.transitionVers(SOUMISE, user.auteur(), null, now);
        appliquerAcceptationAutomatique(r);
        events.publishEvent(ClaimsEvent.ReclamationSoumise.of(r));

        if (r.getLignes().stream().allMatch(LigneReclamation::isAcceptationAutomatique)) {
            String motif = "All lines accepted automatically";
            r.transitionVers(ACCEPTEE, CurrentUser.SYSTEME, motif, now);
            r.ajouterDecision(new DecisionReclamation(ACCEPTEE, CurrentUser.SYSTEME, null, motif, now));
            events.publishEvent(ClaimsEvent.ReclamationTraitee.of(r));
            issueService.executerDecisionFinale(r);
        }
        return DtoMapper.detail(r);
    }

    /** Deadline: N days after reception, except a pure lot-recall claim, which has no deadline. */
    private void verifierDelaiReclamation(Reclamation r, LocalDateTime now) {
        if (r.toutesLignesSont(TypeLigne.RAPPEL_LOT)) {
            return;
        }
        LocalDateTime limite = r.getDateReception().plusDays(properties.delaiReclamationJours());
        if (now.isAfter(limite)) {
            throw new RegleMetierException("Claim deadline exceeded: claims must be submitted within "
                    + properties.delaiReclamationJours() + " days after reception (limit was " + limite + ")");
        }
    }

    private void verifierFournisseurActif(Reclamation r) {
        if (!supplierGateway.verifierFournisseur(r.getFournisseurId()).estActif()) {
            throw new RegleMetierException("Supplier " + r.getFournisseurId() + " is not active");
        }
    }

    private void appliquerAcceptationAutomatique(Reclamation r) {
        r.getLignes().stream()
                .filter(l -> estAcceptableAutomatiquement(l, r))
                .forEach(LigneReclamation::accepterAutomatiquement);
    }

    /**
     * Obvious lines need no supplier review: a lot recall, or a lot that was already close
     * to expiry (less than N months) when it was received.
     */
    boolean estAcceptableAutomatiquement(LigneReclamation ligne, Reclamation r) {
        return switch (ligne.getType()) {
            case RAPPEL_LOT -> true;
            case PEREMPTION_PROCHE -> ligne.getDateExpirationLot() != null && ligne.getDateExpirationLot()
                    .isBefore(r.getDateReception().toLocalDate().plusMonths(properties.seuilPeremptionMois()));
            default -> false;
        };
    }

    // ---------------------------------------------------------------- cancel

    public ReclamationDetail annuler(UUID reclamationId) {
        Reclamation r = reclamationRepository.getOrThrow(reclamationId);
        CurrentUser user = accessGuard.exigerPharmacienProprietaire(r);
        r.transitionVers(ANNULEE, user.auteur(), "Cancelled by the pharmacy", LocalDateTime.now(clock));
        return DtoMapper.detail(r);
    }

    // ---------------------------------------------------------------- UC6: contest

    public ReclamationDetail contester(UUID reclamationId, Requests.Contestation request) {
        Reclamation r = reclamationRepository.getOrThrow(reclamationId);
        CurrentUser user = accessGuard.exigerPharmacienProprietaire(r);
        r.exigerStatut(REFUSEE, PARTIELLEMENT_ACCEPTEE);
        if (r.isContestee() || r.isDecisionFinale()) {
            throw new RegleMetierException("This decision is final and can no longer be contested");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime limite = r.getDateDecisionFournisseur().plusDays(properties.delaiContestationJours());
        if (now.isAfter(limite)) {
            throw new RegleMetierException("Contest deadline exceeded (" + properties.delaiContestationJours()
                    + " days after the supplier decision)");
        }
        r.setContestee(true);
        r.setMotifContestation(request.motif());
        r.transitionVers(EN_LITIGE, user.auteur(), request.motif(), now);
        events.publishEvent(ClaimsEvent.ReclamationEnLitige.of(r, request.motif()));
        return DtoMapper.detail(r);
    }

    // ---------------------------------------------------------------- UC8: change outcome

    public ReclamationDetail changerIssue(UUID reclamationId, UUID ligneId, Requests.ChangerIssue request) {
        Reclamation r = reclamationRepository.getOrThrow(reclamationId);
        accessGuard.exigerPharmacienProprietaire(r);
        if (r.isDecisionFinale() || StatutReclamation.STATUTS_FERMES.contains(r.getStatut())) {
            throw new RegleMetierException("Outcomes are already being executed: they can no longer change");
        }
        LigneReclamation ligne = r.ligne(ligneId);
        if (!ligne.getType().autorise(request.issue())) {
            throw new RegleMetierException("Outcome " + request.issue() + " is not allowed for a "
                    + ligne.getType() + " line");
        }
        ligne.setIssue(request.issue());
        return DtoMapper.detail(r);
    }
}

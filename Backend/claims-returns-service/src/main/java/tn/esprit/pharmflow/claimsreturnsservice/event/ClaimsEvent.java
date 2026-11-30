package tn.esprit.pharmflow.claimsreturnsservice.event;

import tn.esprit.pharmflow.claimsreturnsservice.entity.AutorisationRetour;
import tn.esprit.pharmflow.claimsreturnsservice.entity.LigneRetour;
import tn.esprit.pharmflow.claimsreturnsservice.entity.Reclamation;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Business events of this service (the payloads). They are raised inside the transaction and wrapped in an
 * EventEnvelope (eventId, eventType, producteur, schemaVersion, occurredAt) when published after the commit.
 */
public sealed interface ClaimsEvent {

    String routingKey();

    default String eventType() {
        return getClass().getSimpleName();
    }

    record ReclamationSoumise(UUID reclamationId, String reference, UUID commandeId, UUID pharmacieId,
                              UUID fournisseurId) implements ClaimsEvent {
        public static ReclamationSoumise of(Reclamation r) {
            return new ReclamationSoumise(r.getId(), r.getReference(), r.getCommandeId(), r.getPharmacieId(),
                    r.getFournisseurId());
        }

        public String routingKey() { return "claims.reclamation.soumise"; }
    }

    record ReclamationTraitee(UUID reclamationId, String reference, UUID pharmacieId, UUID fournisseurId,
                              String statut, boolean decisionAdmin) implements ClaimsEvent {
        public static ReclamationTraitee of(Reclamation r) {
            return new ReclamationTraitee(r.getId(), r.getReference(), r.getPharmacieId(), r.getFournisseurId(),
                    r.getStatut().name(), r.getDecisionAdmin() != null);
        }

        public String routingKey() { return "claims.reclamation.traitee"; }
    }

    record ReclamationEnLitige(UUID reclamationId, String reference, UUID pharmacieId, UUID fournisseurId,
                               String motif) implements ClaimsEvent {
        public static ReclamationEnLitige of(Reclamation r, String motif) {
            return new ReclamationEnLitige(r.getId(), r.getReference(), r.getPharmacieId(), r.getFournisseurId(),
                    motif);
        }

        public String routingKey() { return "claims.reclamation.en-litige"; }
    }

    record ReclamationCloturee(UUID reclamationId, String reference, UUID pharmacieId, UUID fournisseurId)
            implements ClaimsEvent {
        public static ReclamationCloturee of(Reclamation r) {
            return new ReclamationCloturee(r.getId(), r.getReference(), r.getPharmacieId(), r.getFournisseurId());
        }

        public String routingKey() { return "claims.reclamation.cloturee"; }
    }

    /** One returned lot inside RetourAccepte / RetourExpedie. */
    record LigneRetourEvent(UUID ligneRetourId, UUID medicamentId, String numeroLot, Integer quantite) {
        static List<LigneRetourEvent> of(List<LigneRetour> lignes) {
            return lignes.stream()
                    .map(l -> new LigneRetourEvent(l.getId(), l.getLigneReclamation().getMedicamentId(),
                            l.getLigneReclamation().getNumeroLot(), l.getQuantiteAutorisee()))
                    .toList();
        }
    }

    /** Inventory puts these quantities in quarantine (still on the shelf, not sellable). */
    record RetourAccepte(UUID autorisationRetourId, String reference, UUID reclamationId, UUID pharmacieId,
                         String modeRetour, LocalDate dateLimite, List<LigneRetourEvent> lignes)
            implements ClaimsEvent {
        public static RetourAccepte of(AutorisationRetour a) {
            return new RetourAccepte(a.getId(), a.getReference(), a.getReclamation().getId(),
                    a.getReclamation().getPharmacieId(), a.getModeRetour().name(), a.getDateLimite(),
                    LigneRetourEvent.of(a.getLignes()));
        }

        public String routingKey() { return "claims.retour.accepte"; }
    }

    /** Inventory removes these quantities from stock (goods handed to the driver). */
    record RetourExpedie(UUID autorisationRetourId, String reference, UUID reclamationId, UUID pharmacieId,
                         List<LigneRetourEvent> lignes) implements ClaimsEvent {
        public static RetourExpedie of(AutorisationRetour a) {
            return new RetourExpedie(a.getId(), a.getReference(), a.getReclamation().getId(),
                    a.getReclamation().getPharmacieId(), LigneRetourEvent.of(a.lignesAExpedier()));
        }

        public String routingKey() { return "claims.retour.expedie"; }
    }

    /** Admin alert: the replacement order could not be created. */
    record RemplacementEchec(UUID reclamationId, String reference, int nombreTentatives, String raison)
            implements ClaimsEvent {
        public static RemplacementEchec of(Reclamation r, int tentatives, String raison) {
            return new RemplacementEchec(r.getId(), r.getReference(), tentatives, raison);
        }

        public String routingKey() { return "claims.remplacement.echec"; }
    }

    /** Admin alert: the pharmacy did not hand the goods over before the deadline. */
    record RetourEnRetard(UUID autorisationRetourId, String reference, UUID reclamationId, UUID pharmacieId,
                          LocalDate dateLimite) implements ClaimsEvent {
        public static RetourEnRetard of(AutorisationRetour a) {
            return new RetourEnRetard(a.getId(), a.getReference(), a.getReclamation().getId(),
                    a.getReclamation().getPharmacieId(), a.getDateLimite());
        }

        public String routingKey() { return "claims.retour.en-retard"; }
    }
}

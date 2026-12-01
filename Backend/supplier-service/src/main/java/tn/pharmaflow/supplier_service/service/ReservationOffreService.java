package tn.pharmaflow.supplier_service.service;

import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Validator;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.pharmaflow.supplier_service.entity.OffreProduit;
import tn.pharmaflow.supplier_service.entity.ReservationOffre;
import tn.pharmaflow.supplier_service.enums.StatutReservation;
import tn.pharmaflow.supplier_service.exception.BusinessException;
import tn.pharmaflow.supplier_service.exception.ConflitConcurrenceException;
import tn.pharmaflow.supplier_service.exception.ResourceNotFoundException;
import tn.pharmaflow.supplier_service.repository.OffreProduitRepository;
import tn.pharmaflow.supplier_service.repository.ReservationOffreRepository;
import tn.pharmaflow.supplier_service.messaging.outbox.OffreEvenements;

@Service
@Transactional(readOnly = true)
public class ReservationOffreService {
    private final OffreProduitRepository offres;
    private final ReservationOffreRepository reservations;
    private final Validator validator;
    private final Clock horloge;
    private final OffreEvenements evenements;

    public ReservationOffreService(OffreProduitRepository offres,
            ReservationOffreRepository reservations, Validator validator, Clock horloge, OffreEvenements evenements) {
        this.offres = offres;
        this.reservations = reservations;
        this.validator = validator;
        this.horloge = horloge;
        this.evenements = evenements;
    }

    @Transactional
    public ReservationOffre creerReservation(UUID offreId, UUID commandeIdExterne,
            Integer quantite, String cleIdempotence, LocalDateTime expireLe) {
        ValidationMetier.requis(offreId, "offreId");
        ValidationMetier.requis(commandeIdExterne, "commandeIdExterne");
        ValidationMetier.requis(expireLe, "expireLe");
        if (quantite == null || quantite <= 0) {
            throw new BusinessException("DONNEES_INVALIDES", "La quantite doit etre strictement positive.");
        }
        if (cleIdempotence == null || cleIdempotence.isBlank() || cleIdempotence.length() > 128) {
            throw new BusinessException("DONNEES_INVALIDES", "La cle d'idempotence est obligatoire (128 caracteres maximum).");
        }
        LocalDateTime expiration = expireLe.truncatedTo(ChronoUnit.MICROS);
        var existante = reservations.findByCleIdempotence(cleIdempotence);
        if (existante.isPresent()) {
            ReservationOffre reservation = existante.get();
            if (reservation.getSupprimeLe() != null) {
                throw new BusinessException("RESERVATION_SUPPRIMEE", "Cette cle appartient a une reservation supprimee; elle ne peut pas etre reutilisee.");
            }
            if (!reservation.getOffre().getId().equals(offreId)
                    || !reservation.getCommandeIdExterne().equals(commandeIdExterne)
                    || !reservation.quantiteDeLaDemandeInitiale().equals(quantite)
                    || !reservation.getExpireLe().equals(expiration)) {
                throw new BusinessException("CLE_IDEMPOTENCE_REUTILISEE", "Cette cle correspond a une autre demande.");
            }
            return reservation;
        }
        if (!expiration.isAfter(maintenant())) {
            throw new BusinessException("EXPIRATION_INVALIDE", "L'expiration doit etre dans le futur.");
        }
        OffreProduit offre = offres.findById(offreId)
                .orElseThrow(() -> new ResourceNotFoundException("Offre", offreId));
        if (!Boolean.TRUE.equals(offre.getActive())) {
            throw new BusinessException("OFFRE_INACTIVE", "Cette offre ne peut pas recevoir de nouvelle reservation.");
        }
        if (offre.getQuantiteDisponible() < quantite) {
            throw new BusinessException("STOCK_INSUFFISANT", "La quantite disponible est insuffisante.");
        }
        ReservationOffre reservation = new ReservationOffre(offre, commandeIdExterne,
                quantite, cleIdempotence, expiration);
        ValidationMetier.verifier(validator, reservation);
        offre.setQuantiteDisponible(offre.getQuantiteDisponible() - quantite);
        try {
            return ConcurrenceMetier.executer(() -> {
                offres.saveAndFlush(offre);
                var resultat = reservations.saveAndFlush(reservation);
                evenements.enregistrerStock(offre);
                return resultat;
            });
        } catch (DataIntegrityViolationException exception) {
            Throwable cause = exception.getMostSpecificCause();
            if (cause instanceof SQLException sql && sql.getErrorCode() == 1062
                    && sql.getMessage().contains("uk_reservation_cle_idempotence")) {
                // La transaction est annulee; une nouvelle tentative relira la cle.
                throw new ConflitConcurrenceException(exception);
            }
            throw new BusinessException("INTEGRITE_RESERVATION", "La reservation n'a pas pu etre enregistree.", exception);
        }
    }

    public ReservationOffre consulterReservation(UUID id) {
        ValidationMetier.requis(id, "id");
        return reservations.findByIdAndSupprimeLeIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation", id));
    }

    public List<ReservationOffre> listerReservations() {
        return reservations.findBySupprimeLeIsNull();
    }

    public List<ReservationOffre> rechercherParCommande(UUID commandeIdExterne) {
        return reservations.findByCommandeIdExterneAndSupprimeLeIsNull(
                ValidationMetier.requis(commandeIdExterne, "commandeIdExterne"));
    }

    public List<ReservationOffre> rechercherParOffre(UUID offreId) {
        ValidationMetier.requis(offreId, "offreId");
        if (!offres.existsById(offreId)) {
            throw new ResourceNotFoundException("Offre", offreId);
        }
        return reservations.findByOffre_IdAndSupprimeLeIsNull(offreId);
    }

    @Transactional
    public ReservationOffre modifierReservation(UUID id, Long version, Integer quantite) {
        if (quantite == null || quantite <= 0) {
            throw new BusinessException("DONNEES_INVALIDES", "La quantite doit etre strictement positive.");
        }
        ReservationOffre reservation = reservationModifiable(id, version);
        if (reservation.getStatut() != StatutReservation.ACTIVE) {
            throw new BusinessException("STATUT_INCOMPATIBLE", "Seule une reservation active peut etre modifiee.");
        }
        if (!reservation.getExpireLe().isAfter(maintenant())) {
            throw new BusinessException("RESERVATION_EXPIREE", "Une reservation echue ne peut plus etre modifiee.");
        }
        OffreProduit offre = reservation.getOffre();
        long difference = (long) quantite - reservation.getQuantite();
        if (difference > 0 && !Boolean.TRUE.equals(offre.getActive())) {
            throw new BusinessException("OFFRE_INACTIVE", "Une offre inactive ne permet pas d'augmenter la reservation.");
        }
        long stock = (long) offre.getQuantiteDisponible() - difference;
        if (stock < 0) {
            throw new BusinessException("STOCK_INSUFFISANT", "La quantite supplementaire depasse le stock libre.");
        }
        if (stock > Integer.MAX_VALUE) {
            throw new BusinessException("STOCK_TROP_ELEVE", "La restitution depasserait la capacite du stock entier.");
        }
        reservation.modifierQuantite(quantite);
        offre.setQuantiteDisponible((int) stock);
        ValidationMetier.verifier(validator, reservation);
        ValidationMetier.verifier(validator, offre);
        return ConcurrenceMetier.executer(() -> {
            offres.saveAndFlush(offre);
            var resultat = reservations.saveAndFlush(reservation);
            if (difference != 0) evenements.enregistrerStock(offre);
            return resultat;
        });
    }

    @Transactional
    public void supprimerReservation(UUID id, Long version) {
        ReservationOffre reservation = reservationModifiable(id, version);
        // Reutilise les transitions/restitutions existantes, dans cette meme transaction.
        libererReservation(id);
        reservation.archiver(maintenant());
        ConcurrenceMetier.executer(() -> reservations.saveAndFlush(reservation));
    }

    private ReservationOffre reservationModifiable(UUID id, Long version) {
        ValidationMetier.requis(version, "version");
        ReservationOffre reservation = consulterReservation(id);
        if (!reservation.getVersion().equals(version)) {
            throw new ConflitConcurrenceException();
        }
        return reservation;
    }

    @Transactional
    public ReservationOffre libererReservation(UUID id) {
        ReservationOffre reservation = consulterReservation(id);
        if (reservation.getStatut() == StatutReservation.LIBEREE
                || reservation.getStatut() == StatutReservation.EXPIREE) {
            return reservation;
        }
        if (reservation.getStatut() == StatutReservation.CONFIRMEE) {
            throw new BusinessException("RESERVATION_CONFIRMEE", "Une reservation confirmee ne peut pas etre liberee par cette operation.");
        }
        StatutReservation cible = reservation.getExpireLe().isAfter(maintenant())
                ? StatutReservation.LIBEREE : StatutReservation.EXPIREE;
        return restituer(reservation, cible);
    }

    @Transactional
    public ReservationOffre confirmerReservation(UUID id) {
        ReservationOffre reservation = consulterReservation(id);
        if (reservation.getStatut() == StatutReservation.CONFIRMEE) {
            return reservation;
        }
        if (reservation.getStatut() != StatutReservation.ACTIVE) {
            throw new BusinessException("STATUT_INCOMPATIBLE", "Seule une reservation active peut etre confirmee.");
        }
        if (!reservation.getExpireLe().isAfter(maintenant())) {
            throw new BusinessException("RESERVATION_EXPIREE", "L'echeance est depassee; traiter les expirations avant de poursuivre.");
        }
        reservation.changerStatut(StatutReservation.CONFIRMEE);
        return ConcurrenceMetier.executer(() -> reservations.saveAndFlush(reservation));
    }

    @Transactional
    public int traiterReservationsExpirees() {
        List<ReservationOffre> expirees = reservations.findByStatutAndExpireLeLessThanEqual(
                StatutReservation.ACTIVE, maintenant());
        for (ReservationOffre reservation : expirees) {
            restituer(reservation, StatutReservation.EXPIREE);
        }
        return expirees.size();
    }

    private ReservationOffre restituer(ReservationOffre reservation, StatutReservation cible) {
        OffreProduit offre = reservation.getOffre();
        try {
            offre.setQuantiteDisponible(Math.addExact(offre.getQuantiteDisponible(), reservation.getQuantite()));
        } catch (ArithmeticException exception) {
            throw new BusinessException("STOCK_TROP_ELEVE", "La restitution depasserait la capacite du stock entier.", exception);
        }
        reservation.changerStatut(cible);
        ValidationMetier.verifier(validator, offre);
        return ConcurrenceMetier.executer(() -> {
            offres.saveAndFlush(offre);
            var resultat = reservations.saveAndFlush(reservation);
            evenements.enregistrerStock(offre);
            return resultat;
        });
    }

    private LocalDateTime maintenant() {
        return LocalDateTime.now(horloge).truncatedTo(ChronoUnit.MICROS);
    }
}

package tn.pharmaflow.supplier_service.messaging.consumer;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.Comparator;
import java.util.HexFormat;
import jakarta.validation.Validator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.pharmaflow.supplier_service.enums.StatutReservation;
import tn.pharmaflow.supplier_service.messaging.event.CommandeAnnuleeEvent;
import tn.pharmaflow.supplier_service.messaging.inbox.InboxRepository;
import tn.pharmaflow.supplier_service.messaging.inbox.MessageInbox;
import tn.pharmaflow.supplier_service.repository.ReservationOffreRepository;
import tn.pharmaflow.supplier_service.service.ReservationOffreService;

@Service
public class AnnulationCommandeService {
    private final InboxRepository inbox;
    private final ReservationOffreRepository reservations;
    private final ReservationOffreService metier;
    private final Validator validator;
    private final Clock horloge;

    public AnnulationCommandeService(InboxRepository inbox, ReservationOffreRepository reservations,
            ReservationOffreService metier, Validator validator, Clock horloge) {
        this.inbox = inbox;
        this.reservations = reservations;
        this.metier = metier;
        this.validator = validator;
        this.horloge = horloge;
    }

    @Transactional
    public int traiter(CommandeAnnuleeEvent evenement) {
        if (evenement == null || !validator.validate(evenement).isEmpty()) {
            throw new MessageMetierException("EVENEMENT_INVALIDE");
        }
        String empreinte = empreinte(evenement);
        var dejaRecu = inbox.findById(evenement.eventId());
        if (dejaRecu.isPresent()) {
            if (!dejaRecu.get().getEmpreinte().equals(empreinte)) {
                throw new MessageMetierException("EVENT_ID_REUTILISE");
            }
            return 0;
        }
        // L'unicite SQL serialise deux receptions du meme eventId; le perdant devra relire.
        inbox.saveAndFlush(new MessageInbox(evenement.eventId(), evenement.commandeIdExterne(), empreinte, horloge.instant()));
        var concernees = reservations.findByCommandeIdExterne(evenement.commandeIdExterne());
        if (concernees.isEmpty()) throw new MessageMetierException("COMMANDE_SANS_RESERVATION");
        if (concernees.stream().anyMatch(r -> r.getStatut() == StatutReservation.CONFIRMEE)) {
            throw new MessageMetierException("ANNULATION_CONFIRMEE_A_ARBITRER");
        }
        concernees.sort(Comparator.comparing(r -> r.getOffre().getId().toString()));
        int nombre = 0;
        for (var reservation : concernees) {
            if (reservation.getSupprimeLe() == null && reservation.getStatut() == StatutReservation.ACTIVE) {
                metier.libererReservation(reservation.getId());
                nombre++;
            }
        }
        return nombre;
    }

    private String empreinte(CommandeAnnuleeEvent evenement) {
        try {
            String valeur = evenement.commandeIdExterne() + "|" + evenement.dateEvenement() + "|" + evenement.schemaVersion();
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(valeur.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}

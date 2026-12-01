package tn.esprit.pharmflow.emergencyservice.messaging;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;

import tn.esprit.pharmflow.emergencyservice.entity.DemandeUrgente;

@Entity
@Table(name = "urgence_ouverte_outbox")
@Getter
public class UrgenceOuverteEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID eventId;

    @Column(nullable = false)
    private Long demandeId;

    @Column(nullable = false)
    private Long medicamentId;

    @Column(nullable = false)
    private Integer quantite;

    @Column(nullable = false)
    private Instant dateCreation;

    protected UrgenceOuverteEvent() {
    }

    public UrgenceOuverteEvent(DemandeUrgente demande) {
        this.demandeId = demande.getId();
        this.medicamentId = demande.getMedicamentId();
        this.quantite = demande.getQuantite();
        this.dateCreation = demande.getDateCreation();
    }
}

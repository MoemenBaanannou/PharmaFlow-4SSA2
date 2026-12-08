package tn.esprit.pharmflow.userservice.messaging;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "utilisateur_desactive_outbox")
public class UtilisateurDesactive {

    @Id
    private UUID eventId;

    @Column(nullable = false)
    private long utilisateurId;

    @Column(nullable = false)
    private Instant dateDesactivation;

    protected UtilisateurDesactive() {
    }

    public UtilisateurDesactive(long utilisateurId) {
        this.eventId = UUID.randomUUID();
        this.utilisateurId = utilisateurId;
        this.dateDesactivation = Instant.now();
    }

    public UUID getEventId() { return eventId; }
    public long getUtilisateurId() { return utilisateurId; }
    public Instant getDateDesactivation() { return dateDesactivation; }
}

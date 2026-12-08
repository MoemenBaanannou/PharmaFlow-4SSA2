package tn.esprit.pharmaflow.order.event;

import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "commande_receptionnee_outbox")
public class CommandeReceptionneeEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID eventId;

    @Column(nullable = false)
    private Long commandeId;

    @Column(nullable = false)
    private Long urgenceId;

    protected CommandeReceptionneeEvent() {
    }

    public CommandeReceptionneeEvent(Long commandeId, Long urgenceId) {
        this.commandeId = commandeId;
        this.urgenceId = urgenceId;
    }

    public UUID getEventId() {
        return eventId;
    }

    public Long getCommandeId() {
        return commandeId;
    }

    public Long getUrgenceId() {
        return urgenceId;
    }
}

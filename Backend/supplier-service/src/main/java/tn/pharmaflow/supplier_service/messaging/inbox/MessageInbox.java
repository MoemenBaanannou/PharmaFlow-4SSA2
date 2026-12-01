package tn.pharmaflow.supplier_service.messaging.inbox;

import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "supplier_inbox")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MessageInbox {
    @Id @Column(nullable = false, updatable = false)
    private UUID id;
    @Column(name = "commande_id", nullable = false, updatable = false)
    private UUID commandeId;
    @Column(nullable = false, updatable = false, length = 64)
    private String empreinte;
    @Column(name = "traite_le", nullable = false, updatable = false)
    private Instant traiteLe;
    @Version @Column(nullable = false)
    private Long version;

    public MessageInbox(UUID id, UUID commandeId, String empreinte, Instant traiteLe) {
        this.id = id;
        this.commandeId = commandeId;
        this.empreinte = empreinte;
        this.traiteLe = traiteLe;
    }
}

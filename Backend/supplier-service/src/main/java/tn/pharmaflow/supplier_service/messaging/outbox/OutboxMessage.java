package tn.pharmaflow.supplier_service.messaging.outbox;

import java.time.Instant;
import java.util.UUID;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "supplier_outbox", indexes = @Index(name = "ix_outbox_reprise", columnList = "etat,prochaine_tentative"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OutboxMessage {
    public enum Etat { EN_ATTENTE, PUBLIE, BLOQUE }
    @Id @Column(nullable = false, updatable = false)
    private UUID id;
    @Column(name = "offre_id", nullable = false, updatable = false)
    private UUID offreId;
    @Column(nullable = false, updatable = false, columnDefinition = "longtext")
    private String payload;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 16)
    private Etat etat = Etat.EN_ATTENTE;
    @Column(nullable = false)
    private int tentatives;
    @Column(name = "cree_le", nullable = false, updatable = false)
    private Instant creeLe;
    @Column(name = "prochaine_tentative", nullable = false)
    private Instant prochaineTentative;
    @Column(name = "publie_le")
    private Instant publieLe;
    @Version @Column(nullable = false)
    private Long version;

    public OutboxMessage(UUID id, UUID offreId, String payload, Instant maintenant) {
        this.id = id;
        this.offreId = offreId;
        this.payload = payload;
        this.creeLe = maintenant;
        this.prochaineTentative = maintenant;
    }

    public void commencerTentative() { tentatives++; }
    public void publier(Instant date) { etat = Etat.PUBLIE; publieLe = date; }
    // Backoff exponentiel plafonne : delai, 2x, 4x... jusqu au plafond, pour survivre a une panne
    // de broker de plusieurs minutes sans passer trop vite en BLOQUE (reprise manuelle).
    public void echouer(Instant maintenant, int maximum, long delaiMillis, long delaiMaxMillis) {
        etat = tentatives >= maximum ? Etat.BLOQUE : Etat.EN_ATTENTE;
        prochaineTentative = maintenant.plusMillis(delaiApresEchec(tentatives, delaiMillis, delaiMaxMillis));
    }

    static long delaiApresEchec(int tentatives, long delaiMillis, long delaiMaxMillis) {
        long plafond = Math.max(delaiMillis, delaiMaxMillis);
        int doublements = Math.max(0, Math.min(tentatives - 1, 62));
        if (delaiMillis > (plafond >> doublements)) return plafond;
        return Math.min(plafond, delaiMillis << doublements);
    }
}

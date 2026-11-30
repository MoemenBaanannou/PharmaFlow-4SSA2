package tn.esprit.pharmflow.claimsreturnsservice.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/** Credit note for one accepted claim line. */
@Entity
@Getter
@Setter
@NoArgsConstructor
public class Avoir {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Reclamation reclamation;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    private LigneReclamation ligne;

    @Column(precision = 12, scale = 3)
    private BigDecimal montant;

    @Enumerated(EnumType.STRING)
    private StatutAvoir statut = StatutAvoir.EN_ATTENTE;

    private LocalDateTime dateEmission;

    public void emettre(BigDecimal montantFinal, LocalDateTime date) {
        this.montant = montantFinal;
        this.statut = StatutAvoir.EMIS;
        this.dateEmission = date;
    }
}

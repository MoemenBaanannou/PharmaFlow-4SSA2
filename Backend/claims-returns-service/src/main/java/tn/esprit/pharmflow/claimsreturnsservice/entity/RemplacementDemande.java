package tn.esprit.pharmflow.claimsreturnsservice.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Tracks the Feign call that asks the Order service for a replacement order.
 * Kept separately so a failed call never rolls back the supplier's decision: it is retried by a scheduler.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
public class RemplacementDemande {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Reclamation reclamation;

    private UUID commandeRemplacementId;

    @Enumerated(EnumType.STRING)
    private StatutRemplacement statut = StatutRemplacement.EN_ATTENTE;

    private int nombreTentatives;
    private String derniereErreur;

    /** Filled when Delivery tells us the replacement order was received (LivraisonReceptionnee event). */
    private LocalDateTime dateLivraisonRemplacement;
}

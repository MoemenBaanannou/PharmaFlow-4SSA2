package tn.esprit.pharmflow.claimsreturnsservice.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/** One decision on a claim (supplier, admin or automatic acceptance), as in the class diagram. */
@Entity
@Getter
@Setter
@NoArgsConstructor
public class DecisionReclamation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Reclamation reclamation;

    @Enumerated(EnumType.STRING)
    private StatutReclamation resultat;

    /** FOURNISSEUR, ADMIN or SYSTEME. */
    private String roleDecideur;
    private String decideurKeycloakId;
    private String justification;
    private LocalDateTime dateDecision;

    public DecisionReclamation(StatutReclamation resultat, String roleDecideur, String decideurKeycloakId,
                               String justification, LocalDateTime dateDecision) {
        this.resultat = resultat;
        this.roleDecideur = roleDecideur;
        this.decideurKeycloakId = decideurKeycloakId;
        this.justification = justification;
        this.dateDecision = dateDecision;
    }
}

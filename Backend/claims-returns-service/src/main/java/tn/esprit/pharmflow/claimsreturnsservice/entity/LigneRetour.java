package tn.esprit.pharmflow.claimsreturnsservice.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/** One claim line inside a return authorization. */
@Entity
@Getter
@Setter
@NoArgsConstructor
public class LigneRetour {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private AutorisationRetour autorisation;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    private LigneReclamation ligneReclamation;

    /** = accepted quantity of the claim line. */
    private Integer quantiteAutorisee;
    private Integer quantiteRecue;

    /** Destroyed on site with a certificate instead of being sent back (expiry / lot recall only). */
    private boolean detruite;
    private String referenceCertificatDestruction;
    private LocalDateTime dateDestruction;

    public boolean estTerminee() {
        return detruite || autorisation.estTerminee();
    }
}

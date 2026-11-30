package tn.esprit.pharmflow.claimsreturnsservice.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.UUID;

/** Audit row written on every status transition (immutable). */
@Entity
@Getter
@NoArgsConstructor
public class HistoriqueStatut {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Reclamation reclamation;

    @Enumerated(EnumType.STRING)
    private StatutReclamation ancienStatut;

    @Enumerated(EnumType.STRING)
    private StatutReclamation nouveauStatut;

    private String auteur;
    private String commentaire;
    private LocalDateTime date;

    public HistoriqueStatut(Reclamation reclamation, StatutReclamation ancienStatut, StatutReclamation nouveauStatut,
                            String auteur, String commentaire, LocalDateTime date) {
        this.reclamation = reclamation;
        this.ancienStatut = ancienStatut;
        this.nouveauStatut = nouveauStatut;
        this.auteur = auteur;
        this.commentaire = commentaire;
        this.date = date;
    }
}

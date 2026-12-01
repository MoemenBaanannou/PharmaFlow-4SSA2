package tn.esprit.pharmflow.emergencyservice.entity;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;

@Entity
@Table(name = "propositions_fournisseurs")
@Getter
public class PropositionFournisseur {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "demande_urgente_id", nullable = false, updatable = false)
    private DemandeUrgente demandeUrgente;

    @Column(nullable = false, updatable = false)
    private Long fournisseurUserId;

    @Column(nullable = false)
    private Integer quantiteProposee;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal prixUnitaire;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatutPropositionFournisseur statut;

    protected PropositionFournisseur() {
    }

    public PropositionFournisseur(DemandeUrgente demandeUrgente, Long fournisseurUserId,
            Integer quantiteProposee, BigDecimal prixUnitaire) {
        this.demandeUrgente = demandeUrgente;
        this.fournisseurUserId = fournisseurUserId;
        this.quantiteProposee = quantiteProposee;
        this.prixUnitaire = prixUnitaire;
        this.statut = StatutPropositionFournisseur.SOUMISE;
    }

    public void updateDetails(Integer quantiteProposee, BigDecimal prixUnitaire) {
        this.quantiteProposee = quantiteProposee;
        this.prixUnitaire = prixUnitaire;
    }
}

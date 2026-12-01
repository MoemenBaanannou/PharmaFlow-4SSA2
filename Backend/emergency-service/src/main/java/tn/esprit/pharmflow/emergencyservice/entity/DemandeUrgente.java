package tn.esprit.pharmflow.emergencyservice.entity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.Getter;

@Entity
@Table(name = "demandes_urgentes")
@Getter
public class DemandeUrgente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long medicamentId;

    @Column(nullable = false)
    private Long pharmacienUserId;

    @Column(nullable = false)
    private Integer quantite;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatutDemandeUrgente statut;

    @Column(nullable = false, updatable = false)
    private Instant dateCreation;

    @OneToMany(mappedBy = "demandeUrgente", cascade = CascadeType.REMOVE)
    private List<PropositionFournisseur> propositions = new ArrayList<>();

    protected DemandeUrgente() {
    }

    public DemandeUrgente(Long medicamentId, Long pharmacienUserId, Integer quantite) {
        this.medicamentId = medicamentId;
        this.pharmacienUserId = pharmacienUserId;
        this.quantite = quantite;
        this.statut = StatutDemandeUrgente.OUVERTE;
        this.dateCreation = Instant.now();
    }

    public void updateDetails(Long medicamentId, Integer quantite) {
        this.medicamentId = medicamentId;
        this.quantite = quantite;
    }
}

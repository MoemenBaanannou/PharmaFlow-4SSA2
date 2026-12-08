package tn.pharmaflow.supplier_service.entity;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import org.hibernate.annotations.ColumnDefault;

@Entity
@Table(name = "offres_produits", indexes = @Index(name = "idx_offres_disponibilite",
        columnList = "medicament_id, quantite_disponible"))
@Getter
public class OffreProduit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "medicament_id", nullable = false, updatable = false)
    private Long medicamentId;

    @Column(nullable = false, updatable = false)
    private Long fournisseurUserId;

    @Column(name = "quantite_disponible", nullable = false)
    private Integer quantiteDisponible;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal prixUnitaire;

    @Column(nullable = false)
    @ColumnDefault("true")
    private boolean active = true;

    protected OffreProduit() {
    }

    public OffreProduit(Long medicamentId, Long fournisseurUserId, Integer quantiteDisponible, BigDecimal prixUnitaire) {
        this.medicamentId = medicamentId;
        this.fournisseurUserId = fournisseurUserId;
        updateAvailability(quantiteDisponible, prixUnitaire);
    }

    public void changeStatus(boolean active) {
        this.active = active;
    }

    public void updateAvailability(Integer quantiteDisponible, BigDecimal prixUnitaire) {
        this.quantiteDisponible = quantiteDisponible;
        this.prixUnitaire = prixUnitaire;
    }
}

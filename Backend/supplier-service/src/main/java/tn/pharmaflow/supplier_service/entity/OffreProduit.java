package tn.pharmaflow.supplier_service.entity;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.CheckConstraint;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "offre_produit", check = {
        @CheckConstraint(name = "ck_offre_prix_positif", constraint = "prix_unitaire > 0"),
        @CheckConstraint(name = "ck_offre_quantite_non_negative", constraint = "quantite_disponible >= 0")
})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class OffreProduit {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    // Identifiant Long du referentiel Pharmacy Inventory (pas de cle etrangere entre bases).
    @NotNull
    @Positive
    @Column(name = "medicament_id_externe", nullable = false)
    private Long medicamentIdExterne;

    @NotNull
    @Column(name = "fournisseur_user_id", nullable = false, updatable = false)
    private UUID fournisseurUserId;

    @NotNull
    @Positive
    @Digits(integer = 15, fraction = 4)
    @Column(name = "prix_unitaire", nullable = false, precision = 19, scale = 4)
    @Setter
    private BigDecimal prixUnitaire;

    @NotBlank
    @Pattern(regexp = "[A-Z]{3}")
    @Column(name = "devise", nullable = false, length = 3)
    @Setter
    private String devise;

    @NotNull
    @PositiveOrZero
    @Column(name = "quantite_disponible", nullable = false)
    @Setter
    private Integer quantiteDisponible;

    @NotNull
    @Column(name = "active", nullable = false)
    @Setter
    private Boolean active = Boolean.TRUE;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @OneToMany(mappedBy = "offre")
    @Getter(AccessLevel.NONE)
    private List<ReservationOffre> reservations = new ArrayList<>();

    public OffreProduit(Long medicamentIdExterne, UUID fournisseurUserId,
            BigDecimal prixUnitaire, String devise, Integer quantiteDisponible) {
        this.medicamentIdExterne = medicamentIdExterne;
        this.fournisseurUserId = fournisseurUserId;
        this.prixUnitaire = prixUnitaire;
        this.devise = devise;
        this.quantiteDisponible = quantiteDisponible;
    }

    public List<ReservationOffre> getReservations() {
        return Collections.unmodifiableList(reservations);
    }

    void ajouterReservation(ReservationOffre reservation) {
        reservations.add(reservation);
    }
}

package tn.pharmaflow.supplier_service.entity;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

import jakarta.persistence.CheckConstraint;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import tn.pharmaflow.supplier_service.enums.StatutReservation;

@Entity
@Table(name = "reservation_offre",
        uniqueConstraints = @UniqueConstraint(name = "uk_reservation_cle_idempotence",
                columnNames = "cle_idempotence"),
        check = @CheckConstraint(name = "ck_reservation_quantite_positive", constraint = "quantite > 0"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ReservationOffre {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "offre_id", nullable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_reservation_offre"))
    private OffreProduit offre;

    @NotNull
    @Column(name = "commande_id_externe", nullable = false, updatable = false)
    private UUID commandeIdExterne;

    @NotNull
    @Positive
    @Column(name = "quantite", nullable = false)
    private Integer quantite;

    // Empreinte de creation : ne pas comparer un rejeu a la quantite modifiee.
    // Nullable pour relire les lignes creees avant cette evolution.
    @Positive
    @Column(name = "quantite_initiale")
    private Integer quantiteInitiale;

    @Column(name = "supprime_le")
    private LocalDateTime supprimeLe;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "statut", nullable = false, length = 16)
    private StatutReservation statut = StatutReservation.ACTIVE;

    @NotBlank
    @Size(max = 128)
    @Column(name = "cle_idempotence", nullable = false, updatable = false,
            columnDefinition = "varchar(128) COLLATE utf8mb4_0900_bin")
    private String cleIdempotence;

    @NotNull
    @Column(name = "expire_le", nullable = false)
    private LocalDateTime expireLe;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    public ReservationOffre(OffreProduit offre, UUID commandeIdExterne,
            Integer quantite, String cleIdempotence, LocalDateTime expireLe) {
        this.offre = Objects.requireNonNull(offre, "Une reservation doit appartenir a une offre");
        this.commandeIdExterne = commandeIdExterne;
        this.quantite = quantite;
        this.quantiteInitiale = quantite;
        this.cleIdempotence = cleIdempotence;
        this.expireLe = expireLe;
        offre.ajouterReservation(this);
    }

    public void changerStatut(StatutReservation nouveauStatut) {
        if (!statut.peutTransitionnerVers(nouveauStatut)) {
            throw new IllegalStateException("Transition de reservation interdite : "
                    + statut + " -> " + nouveauStatut);
        }
        statut = nouveauStatut;
    }

    public Integer quantiteDeLaDemandeInitiale() {
        return quantiteInitiale == null ? quantite : quantiteInitiale;
    }

    public void modifierQuantite(Integer nouvelleQuantite) {
        if (statut != StatutReservation.ACTIVE || supprimeLe != null) {
            throw new IllegalStateException("Seule une reservation active non supprimee peut etre modifiee.");
        }
        if (quantiteInitiale == null) {
            quantiteInitiale = quantite;
        }
        quantite = nouvelleQuantite;
    }

    public void archiver(LocalDateTime date) {
        if (statut != StatutReservation.LIBEREE && statut != StatutReservation.EXPIREE) {
            throw new IllegalStateException("Liberer ou expirer la reservation avant de l'archiver.");
        }
        supprimeLe = Objects.requireNonNull(date);
    }
}

package com.pharmaflow.pharmacyinventoryservice.entity;

import com.pharmaflow.pharmacyinventoryservice.enums.StatutLot;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

@Entity
@Table(name = "lot_stock")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LotStock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "numero_lot", nullable = false)
    private String numeroLot;

    @Column(name = "quantite_disponible", nullable = false)
    private Integer quantiteDisponible;

    @Column(name = "quantite_bloquee", nullable = false)
    @Builder.Default
    private Integer quantiteBloquee = 0;

    @Column(name = "date_peremption", nullable = false)
    private LocalDate datePeremption;

    @Column(name = "date_reception")
    private LocalDate dateReception;

    @Enumerated(EnumType.STRING)
    @Builder.Default
    private StatutLot statut = StatutLot.DISPONIBLE;

    @Column(name = "pharmacie_user_id", nullable = false)
    private Long pharmacieUserId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "medicament_id", nullable = false)
    private Medicament medicament;
}
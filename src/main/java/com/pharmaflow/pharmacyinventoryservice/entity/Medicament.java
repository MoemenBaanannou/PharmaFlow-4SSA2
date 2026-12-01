package com.pharmaflow.pharmacyinventoryservice.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "medicament")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Medicament {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nom;

    @Column(name = "code_cip", unique = true, nullable = false)
    private String codeCIP;

    private String description;
    private String forme;
    private String dosage;

    @Column(name = "prix_reference")
    private BigDecimal prixReference;

    @Builder.Default
    private Boolean actif = true;

    @OneToMany(mappedBy = "medicament", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<LotStock> lots = new ArrayList<>();
}

package com.pharmaflow.pharmacyinventoryservice.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
public class MedicamentResponse {
    private Long id;
    private String nom;
    private String codeCIP;
    private String description;
    private String forme;
    private String dosage;
    private BigDecimal prixReference;
    private Boolean actif;
}
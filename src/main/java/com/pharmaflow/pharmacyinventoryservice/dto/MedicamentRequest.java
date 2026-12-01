package com.pharmaflow.pharmacyinventoryservice.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class MedicamentRequest {

    @NotBlank(message = "Le nom est obligatoire")
    private String nom;

    @NotBlank(message = "Le code CIP est obligatoire")
    private String codeCIP;

    private String description;
    private String forme;
    private String dosage;
    private BigDecimal prixReference;
    private Boolean actif;
}
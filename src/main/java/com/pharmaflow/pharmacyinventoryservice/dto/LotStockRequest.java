package com.pharmaflow.pharmacyinventoryservice.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

@Data
public class LotStockRequest {

    @NotBlank(message = "Le numéro de lot est obligatoire")
    private String numeroLot;

    @NotNull(message = "La quantité est obligatoire")
    @Min(value = 0, message = "La quantité ne peut pas être négative")
    private Integer quantiteDisponible;

    @NotNull(message = "La date de péremption est obligatoire")
    private LocalDate datePeremption;

    private LocalDate dateReception;

    @NotNull(message = "L'identifiant de la pharmacie est obligatoire")
    private Long pharmacieUserId;

    @NotNull(message = "L'identifiant du médicament est obligatoire")
    private Long medicamentId;
}
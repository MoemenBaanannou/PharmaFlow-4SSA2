package com.pharmaflow.pharmacyinventoryservice.dto;

import com.pharmaflow.pharmacyinventoryservice.enums.StatutLot;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;

@Data
@Builder
public class LotStockResponse {
    private Long id;
    private String numeroLot;
    private Integer quantiteDisponible;
    private Integer quantiteBloquee;
    private LocalDate datePeremption;
    private LocalDate dateReception;
    private StatutLot statut;
    private Long pharmacieUserId;
    private Long medicamentId;
    private String medicamentNom;
}

package com.pharmaflow.pharmacyinventoryservice.repository;

import com.pharmaflow.pharmacyinventoryservice.entity.LotStock;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface LotStockRepository extends JpaRepository<LotStock, Long> {

    List<LotStock> findByMedicamentId(Long medicamentId);

    List<LotStock> findByDatePeremptionBefore(LocalDate date);

    boolean existsByNumeroLotAndMedicamentIdAndPharmacieUserId(String numeroLot, Long medicamentId, Long pharmacieUserId);
}
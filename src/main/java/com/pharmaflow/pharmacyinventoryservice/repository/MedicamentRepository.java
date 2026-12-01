package com.pharmaflow.pharmacyinventoryservice.repository;

import com.pharmaflow.pharmacyinventoryservice.entity.Medicament;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MedicamentRepository extends JpaRepository<Medicament, Long> {

    boolean existsByCodeCIP(String codeCIP);

    List<Medicament> findByNomContainingIgnoreCase(String nom);
}

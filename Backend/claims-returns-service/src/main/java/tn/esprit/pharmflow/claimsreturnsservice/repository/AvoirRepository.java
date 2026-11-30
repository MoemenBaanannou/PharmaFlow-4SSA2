package tn.esprit.pharmflow.claimsreturnsservice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.pharmflow.claimsreturnsservice.entity.Avoir;

import java.util.UUID;
import java.util.List;

public interface AvoirRepository extends JpaRepository<Avoir, UUID> {

    List<Avoir> findByReclamationPharmacieId(UUID pharmacieId);

    List<Avoir> findByReclamationFournisseurId(UUID fournisseurId);
}

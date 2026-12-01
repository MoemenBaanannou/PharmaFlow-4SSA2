package tn.pharmaflow.supplier_service.repository;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.pharmaflow.supplier_service.entity.OffreProduit;

public interface OffreProduitRepository extends JpaRepository<OffreProduit, UUID> {

    List<OffreProduit> findByFournisseurUserId(UUID fournisseurUserId);

    List<OffreProduit> findByActiveTrue();

    List<OffreProduit> findByMedicamentIdExterne(UUID medicamentIdExterne);

    List<OffreProduit> findByFournisseurUserIdAndActiveTrue(UUID fournisseurUserId);

    boolean existsByIdAndFournisseurUserId(UUID id, UUID fournisseurUserId);
}

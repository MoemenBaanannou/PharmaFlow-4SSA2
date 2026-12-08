package tn.pharmaflow.supplier_service.repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import tn.pharmaflow.supplier_service.entity.OffreProduit;

public interface OffreProduitRepository extends JpaRepository<OffreProduit, Long> {

    List<OffreProduit> findByFournisseurUserIdOrderById(Long fournisseurUserId);

    List<OffreProduit> findByMedicamentIdAndQuantiteDisponibleGreaterThanEqualAndActiveTrueOrderById(
            Long medicamentId, Integer quantite);

    boolean existsByMedicamentIdAndFournisseurUserIdAndPrixUnitaireAndQuantiteDisponibleGreaterThanEqualAndActiveTrue(
            Long medicamentId, Long fournisseurUserId, BigDecimal prixUnitaire, Integer quantite);

    @Query(value = "select * from offres_produits where id = :id for update", nativeQuery = true)
    Optional<OffreProduit> findByIdForUpdate(@Param("id") Long id);
}

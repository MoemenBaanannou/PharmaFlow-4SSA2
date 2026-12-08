package tn.esprit.pharmaflow.order.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import tn.esprit.pharmaflow.order.entity.Commande;

import java.util.List;

public interface CommandeRepository extends JpaRepository<Commande, Long> {

    @Query(value = "select * from commandes where id = :id for update", nativeQuery = true)
    Optional<Commande> findByIdForUpdate(@Param("id") Long id);
    Optional<Commande> findByUrgenceAcceptationId(Long urgenceId);

    List<Commande> findByPharmacieUserId(Long pharmacieUserId);
    List<Commande> findByStatut(String statut);
}
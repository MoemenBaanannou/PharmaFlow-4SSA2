package tn.esprit.pharmaflow.order.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.pharmaflow.order.entity.Commande;

import java.util.List;

public interface CommandeRepository extends JpaRepository<Commande, Long> {
    List<Commande> findByPharmacieUserId(Long pharmacieUserId);
    List<Commande> findByStatut(String statut);
}
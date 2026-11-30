package tn.esprit.pharmaflow.order.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.pharmaflow.order.entity.LigneCommande;

import java.util.List;

public interface LigneCommandeRepository extends JpaRepository<LigneCommande, Long> {
    List<LigneCommande> findByCommandeId(Long commandeId);
    List<LigneCommande> findByOffreId(Long offreId);
}
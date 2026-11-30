package tn.esprit.pharmflow.claimsreturnsservice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.pharmflow.claimsreturnsservice.entity.RemplacementDemande;
import tn.esprit.pharmflow.claimsreturnsservice.entity.StatutRemplacement;

import java.util.UUID;
import java.util.List;
import java.util.Optional;

public interface RemplacementDemandeRepository extends JpaRepository<RemplacementDemande, UUID> {

    List<RemplacementDemande> findByStatut(StatutRemplacement statut);

    Optional<RemplacementDemande> findByCommandeRemplacementId(UUID commandeId);
}

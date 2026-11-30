package tn.esprit.pharmflow.claimsreturnsservice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import tn.esprit.pharmflow.claimsreturnsservice.entity.LigneReclamation;

import java.util.UUID;

public interface LigneReclamationRepository extends JpaRepository<LigneReclamation, UUID> {

    /** Quantity already claimed on an order line across every non-cancelled claim. */
    @Query("""
            select coalesce(sum(l.quantiteReclamee), 0) from LigneReclamation l
            where l.ligneCommandeId = :ligneCommandeId
              and l.reclamation.statut <> tn.esprit.pharmflow.claimsreturnsservice.entity.StatutReclamation.ANNULEE
            """)
    int quantiteDejaReclamee(@Param("ligneCommandeId") UUID ligneCommandeId);
}

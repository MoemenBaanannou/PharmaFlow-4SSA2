package tn.esprit.pharmflow.claimsreturnsservice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import tn.esprit.pharmflow.claimsreturnsservice.entity.Reclamation;
import tn.esprit.pharmflow.claimsreturnsservice.entity.StatutReclamation;
import tn.esprit.pharmflow.claimsreturnsservice.exception.RessourceIntrouvableException;

import java.util.UUID;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

public interface ReclamationRepository extends JpaRepository<Reclamation, UUID>, JpaSpecificationExecutor<Reclamation> {

    boolean existsByCommandeIdAndStatutNotIn(UUID commandeId, Collection<StatutReclamation> statuts);

    /** Escalation: supplier did not answer before its deadline. */
    List<Reclamation> findByStatutInAndDateLimiteReponseFournisseurBefore(Collection<StatutReclamation> statuts,
                                                                         LocalDateTime limite);

    /** Supplier decisions that were not contested in time become final. */
    List<Reclamation> findByStatutInAndDecisionFinaleFalseAndDateDecisionFournisseurBefore(
            Collection<StatutReclamation> statuts, LocalDateTime limite);

    /** Used to number references REC-yyyy-nnnn. */
    long countByReferenceStartingWith(String prefixe);

    default Reclamation getOrThrow(UUID id) {
        return findById(id).orElseThrow(() -> new RessourceIntrouvableException("Claim " + id + " not found"));
    }
}

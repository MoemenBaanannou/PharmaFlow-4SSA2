package tn.esprit.pharmflow.emergencyservice.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import tn.esprit.pharmflow.emergencyservice.entity.PropositionFournisseur;

public interface PropositionFournisseurRepository extends JpaRepository<PropositionFournisseur, Long> {

    List<PropositionFournisseur> findAllByDemandeUrgente_IdOrderById(Long demandeUrgenteId);

    List<PropositionFournisseur> findAllByFournisseurUserIdOrderById(Long supplierId);

    Optional<PropositionFournisseur> findByIdAndDemandeUrgente_Id(Long id, Long demandeUrgenteId);
}

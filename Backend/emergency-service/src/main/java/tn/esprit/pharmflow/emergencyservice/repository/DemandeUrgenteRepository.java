package tn.esprit.pharmflow.emergencyservice.repository;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import tn.esprit.pharmflow.emergencyservice.entity.DemandeUrgente;

public interface DemandeUrgenteRepository extends JpaRepository<DemandeUrgente, Long> {

    List<DemandeUrgente> findAllByPharmacienUserIdOrderById(Long pharmacistId);

    boolean existsByCommandeId(Long commandeId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select demande from DemandeUrgente demande where demande.id = :id")
    Optional<DemandeUrgente> findByIdForUpdate(@Param("id") Long id);
}

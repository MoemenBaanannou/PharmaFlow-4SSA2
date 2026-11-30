package tn.esprit.pharmflow.claimsreturnsservice.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.esprit.pharmflow.claimsreturnsservice.entity.AutorisationRetour;
import tn.esprit.pharmflow.claimsreturnsservice.entity.StatutRetour;
import tn.esprit.pharmflow.claimsreturnsservice.exception.RessourceIntrouvableException;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface AutorisationRetourRepository extends JpaRepository<AutorisationRetour, UUID> {

    List<AutorisationRetour> findByStatutAndEnRetardFalseAndDateLimiteBefore(StatutRetour statut, LocalDate date);

    default AutorisationRetour getOrThrow(UUID id) {
        return findById(id).orElseThrow(() -> new RessourceIntrouvableException("Return " + id + " not found"));
    }
}

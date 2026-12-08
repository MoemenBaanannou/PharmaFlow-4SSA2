package tn.esprit.pharmflow.userservice.messaging;

import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface UtilisateurDesactiveRepository extends JpaRepository<UtilisateurDesactive, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<UtilisateurDesactive> findFirstByOrderByDateDesactivationAscEventIdAsc();
}

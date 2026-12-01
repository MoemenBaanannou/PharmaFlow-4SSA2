package tn.esprit.pharmflow.emergencyservice.messaging;

import java.util.Optional;
import java.util.UUID;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface UrgenceOuverteOutboxRepository extends JpaRepository<UrgenceOuverteEvent, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<UrgenceOuverteEvent> findFirstByOrderByDateCreationAscEventIdAsc();
}

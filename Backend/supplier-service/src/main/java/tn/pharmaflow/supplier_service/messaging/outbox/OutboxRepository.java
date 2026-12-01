package tn.pharmaflow.supplier_service.messaging.outbox;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface OutboxRepository extends JpaRepository<OutboxMessage, UUID> {
    List<OutboxMessage> findByOffreId(UUID offreId);
    List<OutboxMessage> findByEtatAndProchaineTentativeLessThanEqualOrderByCreeLeAsc(
            OutboxMessage.Etat etat, Instant maintenant, Pageable page);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select m from OutboxMessage m where m.id = :id")
    Optional<OutboxMessage> verrouiller(@Param("id") UUID id);
}

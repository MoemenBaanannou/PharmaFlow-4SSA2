package tn.esprit.pharmaflow.order.repository;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import tn.esprit.pharmaflow.order.event.CommandeReceptionneeEvent;

public interface CommandeReceptionneeOutboxRepository extends JpaRepository<CommandeReceptionneeEvent, UUID> {

    @Query(value = """
            select * from commande_receptionnee_outbox
            order by commande_id, event_id limit 1 for update
            """, nativeQuery = true)
    Optional<CommandeReceptionneeEvent> findFirstByOrderByCommandeIdAscEventIdAsc();
}

package tn.pharmaflow.supplier_service.messaging.inbox;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InboxRepository extends JpaRepository<MessageInbox, UUID> {
}

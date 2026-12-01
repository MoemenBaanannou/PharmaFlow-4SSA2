package tn.pharmaflow.supplier_service.messaging.outbox;

import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import tn.pharmaflow.supplier_service.messaging.config.MessagingProperties;

public class OutboxScheduler {
    private static final Logger LOGGER = LoggerFactory.getLogger(OutboxScheduler.class);
    private final OutboxRepository outbox;
    private final PublicationOutboxService publication;
    private final MessagingProperties proprietes;
    private final Clock horloge;

    public OutboxScheduler(OutboxRepository outbox, PublicationOutboxService publication,
            MessagingProperties proprietes, Clock horloge) {
        this.outbox = outbox;
        this.publication = publication;
        this.proprietes = proprietes;
        this.horloge = horloge;
    }

    @Scheduled(fixedDelayString = "${supplier.messaging.poll-interval-millis:1000}",
            initialDelayString = "${supplier.messaging.initial-delay-millis:10000}")
    public void publierEnAttente() {
        var ids = outbox.findByEtatAndProchaineTentativeLessThanEqualOrderByCreeLeAsc(
                OutboxMessage.Etat.EN_ATTENTE, horloge.instant(), PageRequest.of(0, proprietes.batchSize()))
                .stream().map(OutboxMessage::getId).toList();
        for (var id : ids) {
            try {
                publication.publier(id);
            } catch (RuntimeException exception) {
                LOGGER.warn("Outbox {} : transaction non validee, reprise ulterieure ({}).", id,
                        exception.getClass().getSimpleName());
            }
        }
    }
}

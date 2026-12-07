package tn.pharmaflow.supplier_service.messaging.outbox;

import java.time.Clock;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tn.pharmaflow.supplier_service.messaging.config.MessagingProperties;

@Service
public class PublicationOutboxService {
    private static final Logger LOGGER = LoggerFactory.getLogger(PublicationOutboxService.class);
    private final OutboxRepository outbox;
    private final ObjectProvider<OffreEventPublisher> publishers;
    private final MessagingProperties proprietes;
    private final Clock horloge;

    public PublicationOutboxService(OutboxRepository outbox, ObjectProvider<OffreEventPublisher> publishers,
            MessagingProperties proprietes, Clock horloge) {
        this.outbox = outbox;
        this.publishers = publishers;
        this.proprietes = proprietes;
        this.horloge = horloge;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void publier(UUID id) {
        OutboxMessage message = outbox.verrouiller(id).orElse(null);
        if (message == null || message.getEtat() != OutboxMessage.Etat.EN_ATTENTE
                || message.getProchaineTentative().isAfter(horloge.instant())) return;
        message.commencerTentative();
        try {
            publishers.getObject().publier(message);
            message.publier(horloge.instant());
        } catch (RuntimeException exception) {
            message.echouer(horloge.instant(), proprietes.publicationMaxAttempts(), proprietes.publicationRetryMillis(),
                    proprietes.publicationRetryMaxMillis());
            LOGGER.warn("Outbox {} tentative {} : {} ({}).", id, message.getTentatives(),
                    message.getEtat(), exception.getClass().getSimpleName());
        }
        outbox.saveAndFlush(message);
    }
}

package tn.pharmaflow.supplier_service.messaging.consumer;

import java.util.Locale;
import jakarta.validation.Validator;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.core.retry.RetryTemplate;
import tools.jackson.databind.json.JsonMapper;
import tn.pharmaflow.supplier_service.messaging.event.CommandeAnnuleeEvent;

public class CommandeAnnuleeListener {
    private final AnnulationCommandeService annulations;
    private final JsonMapper json;
    private final Validator validator;
    private final RetryTemplate retry;

    public CommandeAnnuleeListener(AnnulationCommandeService annulations, JsonMapper json,
            Validator validator, RetryTemplate retry) {
        this.annulations = annulations;
        this.json = json;
        this.validator = validator;
        this.retry = retry;
    }

    @RabbitListener(queues = "${supplier.messaging.queue-annulation:supplier.commandes-annulees.v1}",
            containerFactory = "supplierRabbitListenerFactory")
    public void recevoir(Message message) {
        CommandeAnnuleeEvent evenement;
        try {
            String type = message.getMessageProperties().getContentType();
            if (message.getBody().length > 65536 || type == null
                    || !type.toLowerCase(Locale.ROOT).split(";")[0].trim().equals("application/json")) {
                throw new MessageMetierException("FORMAT_MESSAGE_INVALIDE");
            }
            // Type fixe : les en-tetes Java __TypeId__ ne pilotent pas la deserialisation.
            evenement = json.readValue(message.getBody(), CommandeAnnuleeEvent.class);
            if (evenement == null || !validator.validate(evenement).isEmpty()) {
                throw new MessageMetierException("EVENEMENT_INVALIDE");
            }
        } catch (RuntimeException exception) {
            throw new AmqpRejectAndDontRequeueException("Message invalide; DLQ requise.", exception);
        }
        try {
            retry.invoke(() -> { annulations.traiter(evenement); });
        } catch (RuntimeException exception) {
            throw new AmqpRejectAndDontRequeueException("Annulation non traitee; DLQ requise.", exception);
        }
    }
}

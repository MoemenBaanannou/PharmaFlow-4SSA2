package tn.esprit.pharmflow.emergencyservice.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import tn.esprit.pharmflow.emergencyservice.entity.StatutDemandeUrgente;
import tn.esprit.pharmflow.emergencyservice.repository.DemandeUrgenteRepository;

@Component
public class CommandeReceptionneeListener {

    private static final Logger logger = LoggerFactory.getLogger(CommandeReceptionneeListener.class);

    private final DemandeUrgenteRepository demandes;
    private final ObjectMapper objectMapper;

    public CommandeReceptionneeListener(DemandeUrgenteRepository demandes, ObjectMapper objectMapper) {
        this.demandes = demandes;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(queues = "${emergency.messaging.commande-receptionnee-queue:emergency.commande-receptionnee}")
    @Transactional
    public void onCommandeReceptionnee(Message message) {
        CommandeReceptionnee receipt = readReceipt(message);
        demandes.findByIdForUpdate(receipt.urgenceId()).ifPresent(demande -> {
            if (demande.getCommandeId() != null && !demande.getCommandeId().equals(receipt.commandeId())) {
                logger.warn("Ignoring order {} receipt for emergency {} linked to order {}",
                        receipt.commandeId(), demande.getId(), demande.getCommandeId());
                return;
            }

            if (demande.getStatut() == StatutDemandeUrgente.OUVERTE
                    && (demande.getCommandeId() != null || !demandes.existsByCommandeId(receipt.commandeId()))) {
                demande.satisfy(receipt.commandeId());
            }
        });
    }

    private CommandeReceptionnee readReceipt(Message message) {
        try {
            CommandeReceptionnee receipt = objectMapper.readValue(message.getBody(), CommandeReceptionnee.class);
            if (receipt == null || receipt.commandeId() == null || receipt.commandeId() <= 0
                    || receipt.urgenceId() == null || receipt.urgenceId() <= 0) {
                throw new AmqpRejectAndDontRequeueException("CommandeReceptionnee requires positive order and emergency IDs");
            }
            return receipt;
        } catch (JacksonException ex) {
            throw new AmqpRejectAndDontRequeueException("Invalid CommandeReceptionnee JSON", ex);
        }
    }

    private record CommandeReceptionnee(Long commandeId, Long urgenceId) {
    }
}

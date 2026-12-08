package tn.esprit.pharmaflow.order.messaging;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.pharmaflow.order.event.CommandeConfirmeeEvent;
import tn.esprit.pharmaflow.order.event.CommandeReceptionneeEvent;
import tn.esprit.pharmaflow.order.event.LivraisonReceptionneeEvent;
import tn.esprit.pharmaflow.order.repository.CommandeRepository;
import tn.esprit.pharmaflow.order.repository.CommandeReceptionneeOutboxRepository;

@Service
public class OrderRabbitService {

    private final RabbitTemplate rabbitTemplate;
    private final CommandeRepository commandeRepository;
    private final CommandeReceptionneeOutboxRepository receptionOutbox;

    @Value("${pharmaflow.rabbitmq.exchange:pharmaflow.exchange}")
    private String exchangeName;

    @Value("${pharmaflow.rabbitmq.commande-confirmee-routing-key:commande.confirmee}")
    private String commandeConfirmeeRoutingKey;

    public OrderRabbitService(RabbitTemplate rabbitTemplate,
                              CommandeRepository commandeRepository,
                              CommandeReceptionneeOutboxRepository receptionOutbox) {
        this.rabbitTemplate = rabbitTemplate;
        this.commandeRepository = commandeRepository;
        this.receptionOutbox = receptionOutbox;
    }

    public void publierCommandeConfirmee(CommandeConfirmeeEvent event) {
        rabbitTemplate.convertAndSend(exchangeName, commandeConfirmeeRoutingKey, event);
    }

    @RabbitListener(queues = "${pharmaflow.rabbitmq.livraison-receptionnee-queue:livraison.receptionnee.queue}")
    @Transactional
    public void onLivraisonReceptionnee(LivraisonReceptionneeEvent event) {
        if (event == null || event.getCommandeId() == null) {
            return;
        }
        commandeRepository.findByIdForUpdate(event.getCommandeId()).ifPresent(commande -> {
            if ("LIVREE".equals(commande.getStatut())) {
                return;
            }

            commande.setStatut("LIVREE");
            if (commande.getUrgenceId() != null) {
                receptionOutbox.save(new CommandeReceptionneeEvent(commande.getId(), commande.getUrgenceId()));
            }
        });
    }
}

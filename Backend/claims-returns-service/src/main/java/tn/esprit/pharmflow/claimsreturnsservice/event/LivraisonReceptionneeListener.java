package tn.esprit.pharmflow.claimsreturnsservice.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tn.esprit.pharmflow.claimsreturnsservice.config.RabbitConfig;
import tn.esprit.pharmflow.claimsreturnsservice.service.IssueService;

/** UC10: a delivery was received; if it is one of our replacement orders, record it (idempotent). */
@Slf4j
@Component
@Profile("!local")
@RequiredArgsConstructor
public class LivraisonReceptionneeListener {

    private final IssueService issueService;

    @RabbitListener(queues = RabbitConfig.QUEUE_LIVRAISON_RECEPTIONNEE)
    public void onLivraisonReceptionnee(LivraisonReceptionneeEvent event) {
        log.info("LivraisonReceptionnee {} for order {}", event.eventId(), event.commandeId());
        issueService.enregistrerLivraisonRemplacement(event.commandeId(), event.dateReception());
    }
}

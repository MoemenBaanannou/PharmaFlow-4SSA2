package tn.esprit.pharmflow.emergencyservice;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import tn.esprit.pharmflow.emergencyservice.dto.CreateDemandeUrgenteRequest;
import tn.esprit.pharmflow.emergencyservice.entity.StatutDemandeUrgente;
import tn.esprit.pharmflow.emergencyservice.messaging.CommandeReceptionneeListener;
import tn.esprit.pharmflow.emergencyservice.service.DemandeUrgenteService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "emergency.messaging.publish-enabled=false",
        "spring.datasource.url=jdbc:h2:mem:emergency-receipt",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class CommandeReceptionneeListenerTests {

    @Autowired
    private DemandeUrgenteService demandes;

    @Autowired
    private CommandeReceptionneeListener listener;

    @Test
    void satisfiesTheLinkedRequestAndIgnoresDuplicateAndConflictingReceipts() {
        Long id = demandes.create(new CreateDemandeUrgenteRequest(2L, 1L, 12)).id();
        Long otherId = demandes.create(new CreateDemandeUrgenteRequest(3L, 1L, 6)).id();

        listener.onCommandeReceptionnee(receipt(123, id));
        listener.onCommandeReceptionnee(receipt(123, id));
        listener.onCommandeReceptionnee(receipt(456, id));
        listener.onCommandeReceptionnee(receipt(123, otherId));

        var demande = demandes.findById(id).orElseThrow();
        assertThat(demande.statut()).isEqualTo(StatutDemandeUrgente.SATISFAITE);
        assertThat(demande.commandeId()).isEqualTo(123L);
        assertThat(demandes.findById(otherId).orElseThrow().statut()).isEqualTo(StatutDemandeUrgente.OUVERTE);
    }

    @Test
    void rejectsAReceiptMissingItsOrderId() {
        Message invalid = new Message("{\"urgenceId\":8}".getBytes(StandardCharsets.UTF_8));
        assertThatThrownBy(() -> listener.onCommandeReceptionnee(invalid))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
    }

    private Message receipt(long commandeId, long urgenceId) {
        String json = "{\"commandeId\":%d,\"urgenceId\":%d}".formatted(commandeId, urgenceId);
        return new Message(json.getBytes(StandardCharsets.UTF_8));
    }
}

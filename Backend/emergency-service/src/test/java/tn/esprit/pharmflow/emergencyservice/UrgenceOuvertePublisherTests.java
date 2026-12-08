package tn.esprit.pharmflow.emergencyservice;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.ReturnedMessage;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import tn.esprit.pharmflow.emergencyservice.dto.CreateDemandeUrgenteRequest;
import tn.esprit.pharmflow.emergencyservice.dto.DemandeUrgenteResponse;
import tn.esprit.pharmflow.emergencyservice.messaging.UrgenceOuverteOutboxRepository;
import tn.esprit.pharmflow.emergencyservice.messaging.UrgenceOuvertePublisher;
import tn.esprit.pharmflow.emergencyservice.service.DemandeUrgenteService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "emergency.messaging.publish-enabled=false",
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "spring.datasource.url=jdbc:h2:mem:emergency-outbox",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class UrgenceOuvertePublisherTests {

    @Autowired
    private DemandeUrgenteService service;

    @Autowired
    private UrgenceOuvertePublisher publisher;

    @Autowired
    private UrgenceOuverteOutboxRepository outbox;

    @Autowired
    private TransactionTemplate transactions;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private RabbitTemplate rabbitTemplate;

    @BeforeEach
    void clearOutbox() {
        outbox.deleteAll();
    }

    @Test
    void retriesAnUnroutableEventAndKeepsTheSameEventId() {
        DemandeUrgenteResponse demande = service.create(new CreateDemandeUrgenteRequest(12L, 8L, 20));
        assertThat(outbox.count()).isEqualTo(1);
        verify(rabbitTemplate, never()).send(any(String.class), any(String.class),
                any(Message.class), any(CorrelationData.class));

        List<Message> attempts = new ArrayList<>();
        doAnswer(invocation -> {
            Message message = invocation.getArgument(2);
            CorrelationData correlation = invocation.getArgument(3);
            if (attempts.isEmpty()) {
                correlation.setReturned(new ReturnedMessage(message, 312, "NO_ROUTE",
                        "pharmflow.events", "emergency.urgence-ouverte"));
            }
            attempts.add(message);
            correlation.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbitTemplate).send(eq("pharmflow.events"), eq("emergency.urgence-ouverte"),
                any(Message.class), any(CorrelationData.class));

        publisher.publishNext();
        assertThat(outbox.count()).isEqualTo(1);

        publisher.publishNext();
        assertThat(outbox.count()).isZero();
        assertThat(attempts).hasSize(2);
        Message delivered = attempts.get(1);
        assertThat(delivered.getMessageProperties().getType()).isEqualTo("UrgenceOuverte");
        assertThat(delivered.getMessageProperties().getContentType()).isEqualTo("application/json");
        assertThat(delivered.getMessageProperties().getDeliveryMode()).isEqualTo(MessageDeliveryMode.PERSISTENT);
        assertThat(delivered.getMessageProperties().getMessageId())
                .isEqualTo(attempts.get(0).getMessageProperties().getMessageId());

        JsonNode payload = objectMapper.readTree(delivered.getBody());
        assertThat(payload.get("eventId").asString()).isEqualTo(delivered.getMessageProperties().getMessageId());
        assertThat(payload.get("demandeId").asLong()).isEqualTo(demande.id());
        assertThat(payload.get("medicamentId").asLong()).isEqualTo(12);
        assertThat(payload.get("quantite").asInt()).isEqualTo(20);
        assertThat(payload.get("dateCreation").isString()).isTrue();
    }

    @Test
    void retainsTheEventWhenTheBrokerIsUnavailable() {
        service.create(new CreateDemandeUrgenteRequest(12L, 8L, 20));
        doThrow(new AmqpException("Broker unavailable")).when(rabbitTemplate)
                .send(any(String.class), any(String.class), any(Message.class), any(CorrelationData.class));

        publisher.publishNext();

        assertThat(outbox.count()).isEqualTo(1);
    }

    @Test
    void rollsBackTheEventWithTheRequest() {
        transactions.executeWithoutResult(transaction -> {
            service.create(new CreateDemandeUrgenteRequest(12L, 8L, 20));
            transaction.setRollbackOnly();
        });

        assertThat(outbox.count()).isZero();
        publisher.publishNext();
        verify(rabbitTemplate, never()).send(any(String.class), any(String.class),
                any(Message.class), any(CorrelationData.class));
    }
}

package tn.esprit.pharmflow.userservice.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import tools.jackson.databind.ObjectMapper;

class UserDeactivationPublisherTests {

    @Test
    void keepsTheSameEventUntilRabbitConfirmsRouting() {
        var event = new UtilisateurDesactive(42L);
        var outbox = mock(UtilisateurDesactiveRepository.class);
        var rabbit = mock(RabbitTemplate.class);
        var json = new ObjectMapper();
        var publisher = new UserDeactivationPublisher(outbox, rabbit, new TopicExchange("pharmflow.events"), json);
        when(outbox.findFirstByOrderByDateDesactivationAscEventIdAsc()).thenReturn(Optional.of(event));

        doAnswer(call -> {
            verifyMessage(call.getArgument(2), event, json);
            call.<CorrelationData>getArgument(3).getFuture().complete(new CorrelationData.Confirm(false, "retry"));
            return null;
        }).doAnswer(call -> {
            verifyMessage(call.getArgument(2), event, json);
            call.<CorrelationData>getArgument(3).getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbit).send(eq("pharmflow.events"), eq("user.utilisateur-desactive"), any(Message.class),
                any(CorrelationData.class));

        publisher.publishNext();
        verify(outbox, never()).delete(event);
        publisher.publishNext();
        verify(outbox).delete(event);
    }

    private void verifyMessage(Message message, UtilisateurDesactive event, ObjectMapper json) {
        var payload = json.readTree(message.getBody());
        assertThat(payload.get("utilisateurId").asLong()).isEqualTo(42L);
        assertThat(payload.get("eventId").asString()).isEqualTo(event.getEventId().toString());
        assertThat(message.getMessageProperties().getType()).isEqualTo("UtilisateurDesactive");
    }
}

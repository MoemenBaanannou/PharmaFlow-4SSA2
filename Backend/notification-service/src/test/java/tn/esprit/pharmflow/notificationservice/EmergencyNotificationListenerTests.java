package tn.esprit.pharmflow.notificationservice;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:notifications;MODE=PostgreSQL",
        "spring.datasource.username=sa",
        "spring.rabbitmq.listener.simple.auto-startup=false"
})
class EmergencyNotificationListenerTests {

    @Autowired
    private EmergencyNotificationListener listener;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void recordsAnUrgentRequestOnceWhenTheMessageIsRedelivered() {
        Message event = message("""
                {
                    "eventId": "4ee956e2-bdb6-4d94-91bf-3c3aa97c3622",
                    "demandeId": 17,
                    "medicamentId": 3,
                    "quantite": 12,
                    "dateCreation": "2026-12-01T10:00:00Z"
                }
                """);
        listener.onUrgenceOuverte(event);
        listener.onUrgenceOuverte(event);

        assertThat(jdbc.queryForList("SELECT demande_id, medicament_id, quantite FROM notifications_urgence"))
                .singleElement()
                .satisfies(row -> {
                    assertThat(row.get("DEMANDE_ID")).isEqualTo(17L);
                    assertThat(row.get("MEDICAMENT_ID")).isEqualTo(3L);
                    assertThat(row.get("QUANTITE")).isEqualTo(12);
                });
    }

    @Test
    void rejectsInvalidEventsWithoutRequeueing() {
        assertThatThrownBy(() -> listener.onUrgenceOuverte(message("{")))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
        assertThatThrownBy(() -> listener.onUrgenceOuverte(message("{}")))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
    }

    private Message message(String json) {
        return new Message(json.getBytes(StandardCharsets.UTF_8));
    }
}

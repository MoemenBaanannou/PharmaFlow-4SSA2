package tn.esprit.pharmflow.notificationservice;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
@DependsOnDatabaseInitialization
public class EmergencyNotificationListener {

    private static final Logger logger = LoggerFactory.getLogger(EmergencyNotificationListener.class);

    private final JdbcTemplate jdbc;
    private final ObjectMapper objectMapper;

    public EmergencyNotificationListener(JdbcTemplate jdbc, ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.objectMapper = objectMapper;
    }

    @RabbitListener(bindings = @QueueBinding(
            value = @Queue(value = "${pharmflow.rabbitmq.urgence-ouverte-queue:notification.urgence-ouverte}", durable = "true"),
            exchange = @Exchange(value = "${pharmflow.rabbitmq.events-exchange:pharmflow.events}", type = "topic"),
            key = "emergency.urgence-ouverte"))
    public void onUrgenceOuverte(Message message) {
        UrgenceOuverte event = readEvent(message);
        int inserted = jdbc.update("""
                INSERT INTO notifications_urgence (event_id, demande_id, medicament_id, quantite, date_creation)
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT DO NOTHING
                """, event.eventId(), event.demandeId(), event.medicamentId(), event.quantite(),
                event.dateCreation().atOffset(ZoneOffset.UTC));
        if (inserted == 1) {
            logger.info("UrgenceOuverte {} recorded for emergency {}", event.eventId(), event.demandeId());
        }
    }

    private UrgenceOuverte readEvent(Message message) {
        try {
            UrgenceOuverte event = objectMapper.readValue(message.getBody(), UrgenceOuverte.class);
            if (event == null || event.eventId() == null || event.demandeId() <= 0
                    || event.medicamentId() <= 0 || event.quantite() <= 0 || event.dateCreation() == null) {
                throw new AmqpRejectAndDontRequeueException("UrgenceOuverte requires an event ID, a date and positive values");
            }
            return event;
        } catch (JacksonException ex) {
            throw new AmqpRejectAndDontRequeueException("Invalid UrgenceOuverte JSON", ex);
        }
    }

    private record UrgenceOuverte(UUID eventId, long demandeId, long medicamentId, int quantite, Instant dateCreation) {
    }
}

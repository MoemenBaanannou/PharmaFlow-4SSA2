package tn.esprit.pharmflow.emergencyservice.messaging;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Component
public class UrgenceOuvertePublisher {

    private static final Logger logger = LoggerFactory.getLogger(UrgenceOuvertePublisher.class);

    private final UrgenceOuverteOutboxRepository outbox;
    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;
    private final TopicExchange eventsExchange;

    public UrgenceOuvertePublisher(UrgenceOuverteOutboxRepository outbox, RabbitTemplate rabbitTemplate,
            ObjectMapper objectMapper, @Qualifier("pharmflowEventsExchange") TopicExchange eventsExchange) {
        this.outbox = outbox;
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
        this.eventsExchange = eventsExchange;
    }

    @Scheduled(fixedDelayString = "${emergency.messaging.publish-delay:2000}")
    @Transactional
    public void publishNext() {
        outbox.findFirstByOrderByDateCreationAscEventIdAsc().ifPresent(this::publish);
    }

    private void publish(UrgenceOuverteEvent event) {
        Message message = MessageBuilder.withBody(objectMapper.writeValueAsBytes(event))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                .setMessageId(event.getEventId().toString())
                .setType("UrgenceOuverte")
                .build();
        CorrelationData correlation = new CorrelationData();

        try {
            rabbitTemplate.send(eventsExchange.getName(),
                    EmergencyRabbitConfiguration.URGENCE_OUVERTE_KEY, message, correlation);
            CorrelationData.Confirm confirm = correlation.getFuture().get(5, TimeUnit.SECONDS);
            if (!confirm.ack() || correlation.getReturned() != null) {
                logger.warn("RabbitMQ did not confirm routing for UrgenceOuverte event {}. Retrying.",
                        event.getEventId());
                return;
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return;
        } catch (AmqpException | ExecutionException | TimeoutException ex) {
            logger.warn("Could not publish UrgenceOuverte event {}. Retrying: {}", event.getEventId(), ex.toString());
            return;
        }

        outbox.delete(event);
    }
}

package tn.esprit.pharmflow.userservice.messaging;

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
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@Component
@ConditionalOnProperty(name = "user.messaging.enabled", matchIfMissing = true)
public class UserDeactivationPublisher {

    private static final Logger logger = LoggerFactory.getLogger(UserDeactivationPublisher.class);

    private final UtilisateurDesactiveRepository outbox;
    private final RabbitTemplate rabbit;
    private final TopicExchange exchange;
    private final ObjectMapper json;

    public UserDeactivationPublisher(UtilisateurDesactiveRepository outbox, RabbitTemplate rabbit,
            TopicExchange exchange, ObjectMapper json) {
        this.outbox = outbox;
        this.rabbit = rabbit;
        this.exchange = exchange;
        this.json = json;
    }

    @Scheduled(fixedDelayString = "${user.messaging.publish-delay:2000}")
    @Transactional
    public void publishNext() {
        outbox.findFirstByOrderByDateDesactivationAscEventIdAsc().ifPresent(this::send);
    }

    private void send(UtilisateurDesactive event) {
        Message message = MessageBuilder.withBody(json.writeValueAsBytes(event))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                .setMessageId(event.getEventId().toString())
                .setType("UtilisateurDesactive")
                .build();
        CorrelationData correlation = new CorrelationData();

        try {
            rabbit.send(exchange.getName(), UserEvents.ROUTING_KEY, message, correlation);
            CorrelationData.Confirm confirmation = correlation.getFuture().get(5, TimeUnit.SECONDS);
            if (confirmation.ack() && correlation.getReturned() == null) {
                outbox.delete(event);
            } else {
                logger.warn("RabbitMQ did not confirm routing for user event {}", event.getEventId());
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (AmqpException | ExecutionException | TimeoutException ex) {
            logger.warn("User event {} will be retried: {}", event.getEventId(), ex.toString());
        }
    }
}

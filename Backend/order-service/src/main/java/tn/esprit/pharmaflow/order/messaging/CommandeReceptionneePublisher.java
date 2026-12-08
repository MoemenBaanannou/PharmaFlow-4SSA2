package tn.esprit.pharmaflow.order.messaging;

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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import tn.esprit.pharmaflow.order.event.CommandeReceptionneeEvent;
import tn.esprit.pharmaflow.order.repository.CommandeReceptionneeOutboxRepository;

@Component
public class CommandeReceptionneePublisher {

    private static final Logger logger = LoggerFactory.getLogger(CommandeReceptionneePublisher.class);

    private final CommandeReceptionneeOutboxRepository outbox;
    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;
    private final String exchange;
    private final String routingKey;

    public CommandeReceptionneePublisher(CommandeReceptionneeOutboxRepository outbox, RabbitTemplate rabbitTemplate,
            ObjectMapper objectMapper,
            @Value("${pharmaflow.rabbitmq.exchange:pharmaflow.exchange}") String exchange,
            @Value("${pharmaflow.rabbitmq.commande-receptionnee-routing-key:commande.receptionnee}") String routingKey) {
        this.outbox = outbox;
        this.rabbitTemplate = rabbitTemplate;
        this.objectMapper = objectMapper;
        this.exchange = exchange;
        this.routingKey = routingKey;
    }

    @Scheduled(fixedDelayString = "${order.messaging.publish-delay:2000}")
    @Transactional
    public void publishNext() {
        outbox.findFirstByOrderByCommandeIdAscEventIdAsc().ifPresent(this::send);
    }

    private void send(CommandeReceptionneeEvent event) {
        Message message = MessageBuilder.withBody(objectMapper.writeValueAsBytes(event))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                .setMessageId(event.getEventId().toString())
                .setType("CommandeReceptionnee")
                .build();
        CorrelationData correlation = new CorrelationData();
        try {
            rabbitTemplate.send(exchange, routingKey, message, correlation);
            CorrelationData.Confirm confirm = correlation.getFuture().get(5, TimeUnit.SECONDS);
            if (!confirm.ack() || correlation.getReturned() != null) {
                logger.warn("RabbitMQ did not confirm routing for CommandeReceptionnee {}. Retrying.", event.getEventId());
                return;
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return;
        } catch (AmqpException | ExecutionException | TimeoutException ex) {
            logger.warn("Could not publish CommandeReceptionnee {}. Retrying: {}", event.getEventId(), ex.toString());
            return;
        }
        outbox.delete(event);
    }
}

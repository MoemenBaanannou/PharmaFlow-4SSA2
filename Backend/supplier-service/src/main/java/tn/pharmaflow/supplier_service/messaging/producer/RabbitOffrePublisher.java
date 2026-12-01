package tn.pharmaflow.supplier_service.messaging.producer;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import tn.pharmaflow.supplier_service.messaging.config.MessagingProperties;
import tn.pharmaflow.supplier_service.messaging.outbox.OffreEventPublisher;
import tn.pharmaflow.supplier_service.messaging.outbox.OutboxMessage;

public class RabbitOffrePublisher implements OffreEventPublisher {
    private final RabbitTemplate rabbit;
    private final MessagingProperties proprietes;

    public RabbitOffrePublisher(RabbitTemplate rabbit, MessagingProperties proprietes) {
        this.rabbit = rabbit;
        this.proprietes = proprietes;
    }

    @Override
    public void publier(OutboxMessage message) {
        var correlation = new CorrelationData(message.getId().toString());
        var amqp = MessageBuilder.withBody(message.getPayload().getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON).setContentEncoding("UTF-8")
                .setMessageId(message.getId().toString()).setType("OffreModifiee")
                .setDeliveryMode(MessageDeliveryMode.PERSISTENT).build();
        try {
            rabbit.send(proprietes.exchangeOffres(), proprietes.routingOffre(), amqp, correlation);
            var confirmation = correlation.getFuture().get(proprietes.confirmTimeoutMillis(), TimeUnit.MILLISECONDS);
            if (!confirmation.ack() || correlation.getReturned() != null) {
                throw new AmqpException("Publication non confirmee ou message non route.");
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new AmqpException("Publication interrompue.", exception);
        } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException exception) {
            throw new AmqpException("Confirmation de publication indisponible.", exception);
        }
    }
}

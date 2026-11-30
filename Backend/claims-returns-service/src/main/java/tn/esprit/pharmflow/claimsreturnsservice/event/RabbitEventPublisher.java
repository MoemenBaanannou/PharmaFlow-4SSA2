package tn.esprit.pharmflow.claimsreturnsservice.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import tn.esprit.pharmflow.claimsreturnsservice.config.RabbitConfig;

@Slf4j
@Component
@Profile("!local")
@RequiredArgsConstructor
public class RabbitEventPublisher implements EventPublisher {

    private final RabbitTemplate rabbitTemplate;

    @Override
    public void publier(EventEnvelope<? extends ClaimsEvent> event) {
        String routingKey = event.payload().routingKey();
        try {
            rabbitTemplate.convertAndSend(RabbitConfig.EXCHANGE, routingKey, event);
            log.info("Published {} ({})", routingKey, event.eventId());
        } catch (AmqpException e) {
            // The business change is already committed: log loudly rather than fail the HTTP call.
            log.error("Could not publish {} ({}): {}", routingKey, event.eventId(), e.getMessage());
        }
    }
}

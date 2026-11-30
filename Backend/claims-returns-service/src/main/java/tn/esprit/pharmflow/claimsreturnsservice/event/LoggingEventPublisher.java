package tn.esprit.pharmflow.claimsreturnsservice.event;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Local profile: no RabbitMQ, events are only logged. */
@Slf4j
@Component
@Profile("local")
public class LoggingEventPublisher implements EventPublisher {

    @Override
    public void publier(EventEnvelope<? extends ClaimsEvent> event) {
        log.info("[EVENT] {} -> {}", event.payload().routingKey(), event);
    }
}

package tn.esprit.pharmflow.claimsreturnsservice.event;

/** Sends an event out of the service (RabbitMQ, or the log in the local profile). */
public interface EventPublisher {

    void publier(EventEnvelope<? extends ClaimsEvent> event);
}

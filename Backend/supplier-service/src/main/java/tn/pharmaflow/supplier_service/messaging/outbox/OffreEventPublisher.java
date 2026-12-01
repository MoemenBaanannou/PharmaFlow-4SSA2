package tn.pharmaflow.supplier_service.messaging.outbox;

@FunctionalInterface
public interface OffreEventPublisher {
    void publier(OutboxMessage message);
}

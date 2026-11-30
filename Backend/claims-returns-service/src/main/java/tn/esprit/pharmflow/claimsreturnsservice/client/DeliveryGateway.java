package tn.esprit.pharmflow.claimsreturnsservice.client;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import java.util.UUID;
import tn.esprit.pharmflow.claimsreturnsservice.client.dto.LivraisonDto;

/** Resilient access to delivery-service: retry + circuit breaker, fail fast with a 503 when it is down. */
@Slf4j
@Component
@RequiredArgsConstructor
public class DeliveryGateway {

    private static final String SERVICE = "delivery-service";

    private final DeliveryClient deliveryClient;

    @Retry(name = SERVICE)
    @CircuitBreaker(name = SERVICE, fallbackMethod = "fallback")
    public LivraisonDto getLivraisonParCommande(UUID commandeId) {
        return deliveryClient.getLivraisonParCommande(commandeId);
    }

    private LivraisonDto fallback(UUID commandeId, Throwable t) {
        log.warn("delivery-service call for order {} failed: {}", commandeId, t.toString());
        throw Fallbacks.toException(SERVICE, t);
    }
}

package tn.esprit.pharmflow.claimsreturnsservice.client;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tn.esprit.pharmflow.claimsreturnsservice.client.dto.LotDto;

/** Resilient access to pharmacy-inventory-service. */
@Slf4j
@Component
@RequiredArgsConstructor
public class InventoryGateway {

    private static final String SERVICE = "inventory-service";

    private final InventoryClient inventoryClient;

    @Retry(name = SERVICE)
    @CircuitBreaker(name = SERVICE, fallbackMethod = "fallback")
    public LotDto getLot(String numeroLot) {
        return inventoryClient.getLot(numeroLot);
    }

    private LotDto fallback(String numeroLot, Throwable t) {
        log.warn("inventory-service call for lot {} failed: {}", numeroLot, t.toString());
        throw Fallbacks.toException(SERVICE, t);
    }
}

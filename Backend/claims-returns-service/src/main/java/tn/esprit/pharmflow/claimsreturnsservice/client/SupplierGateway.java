package tn.esprit.pharmflow.claimsreturnsservice.client;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import java.util.UUID;
import tn.esprit.pharmflow.claimsreturnsservice.client.dto.FournisseurVerificationDto;

/** Resilient access to supplier-service. */
@Slf4j
@Component
@RequiredArgsConstructor
public class SupplierGateway {

    private static final String SERVICE = "supplier-service";

    private final SupplierClient supplierClient;

    @Retry(name = SERVICE)
    @CircuitBreaker(name = SERVICE, fallbackMethod = "fallback")
    public FournisseurVerificationDto verifierFournisseur(UUID fournisseurId) {
        return supplierClient.verifierFournisseur(fournisseurId);
    }

    private FournisseurVerificationDto fallback(UUID fournisseurId, Throwable t) {
        log.warn("supplier-service verification of {} failed: {}", fournisseurId, t.toString());
        throw Fallbacks.toException(SERVICE, t);
    }
}

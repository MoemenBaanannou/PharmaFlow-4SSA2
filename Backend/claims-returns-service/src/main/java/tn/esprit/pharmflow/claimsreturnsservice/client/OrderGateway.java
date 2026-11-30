package tn.esprit.pharmflow.claimsreturnsservice.client;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import java.util.UUID;
import tn.esprit.pharmflow.claimsreturnsservice.client.dto.CommandeDto;
import tn.esprit.pharmflow.claimsreturnsservice.client.dto.CommandeRemplacementRequest;
import tn.esprit.pharmflow.claimsreturnsservice.client.dto.CommandeRemplacementResponse;
import tn.esprit.pharmflow.claimsreturnsservice.exception.ConflitDistantException;

/** Resilient access to order-service. The business layer never calls OrderClient directly. */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderGateway {

    private static final String SERVICE = "order-service";

    private final OrderClient orderClient;

    @Retry(name = SERVICE)
    @CircuitBreaker(name = SERVICE, fallbackMethod = "getCommandeFallback")
    public CommandeDto getCommande(UUID commandeId) {
        return orderClient.getCommande(commandeId);
    }

    /**
     * Not retried here (POST): a technical failure becomes a "pending" result and the
     * replacement scheduler tries again later. A 409 (no stock at the supplier) is passed through.
     */
    @CircuitBreaker(name = SERVICE, fallbackMethod = "creerRemplacementFallback")
    public ResultatRemplacement creerCommandeRemplacement(CommandeRemplacementRequest request) {
        CommandeRemplacementResponse response = orderClient.creerCommandeRemplacement(request);
        return ResultatRemplacement.cree(response.commandeId());
    }

    private CommandeDto getCommandeFallback(UUID commandeId, Throwable t) {
        log.warn("order-service GET /api/commandes/{} failed: {}", commandeId, t.toString());
        throw Fallbacks.toException(SERVICE, t);
    }

    private ResultatRemplacement creerRemplacementFallback(CommandeRemplacementRequest request, Throwable t) {
        if (t instanceof ConflitDistantException conflit) {
            throw conflit;
        }
        log.warn("Replacement order for claim {} postponed: {}", request.reclamationId(), t.toString());
        return ResultatRemplacement.enAttente(Fallbacks.toException(SERVICE, t).getMessage());
    }

    /** Either the replacement order id, or the reason it is still pending. */
    public record ResultatRemplacement(UUID commandeId, String erreur) {

        public static ResultatRemplacement cree(UUID commandeId) {
            return new ResultatRemplacement(commandeId, null);
        }

        public static ResultatRemplacement enAttente(String erreur) {
            return new ResultatRemplacement(null, erreur);
        }

        public boolean estCree() {
            return commandeId != null;
        }
    }
}

package tn.esprit.pharmflow.claimsreturnsservice.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import tn.esprit.pharmflow.claimsreturnsservice.client.dto.CommandeDto;
import tn.esprit.pharmflow.claimsreturnsservice.client.dto.CommandeRemplacementRequest;
import tn.esprit.pharmflow.claimsreturnsservice.client.dto.CommandeRemplacementResponse;

import java.util.UUID;

/*
 * Owner: Aziz (Order Service).
 * CONTRACT PROPOSAL - order-service has no controller yet; to be confirmed with Aziz (see CONTRACTS.md).
 * Empty clients.order.url -> resolved through Eureka; set it to call a stub directly.
 */
@FeignClient(name = "order-service", url = "${clients.order.url:}")
public interface OrderClient {

    @GetMapping("/api/orders/{id}")
    CommandeDto getCommande(@PathVariable("id") UUID id);

    /** Idempotent on reclamationId. 201 = created (or already existing), 409 = supplier stock unavailable. */
    @PostMapping("/api/orders/replacement")
    CommandeRemplacementResponse creerCommandeRemplacement(@RequestBody CommandeRemplacementRequest request);
}

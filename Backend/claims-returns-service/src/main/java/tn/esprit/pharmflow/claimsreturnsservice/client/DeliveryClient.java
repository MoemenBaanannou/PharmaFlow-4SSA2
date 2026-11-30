package tn.esprit.pharmflow.claimsreturnsservice.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tn.esprit.pharmflow.claimsreturnsservice.client.dto.LivraisonDto;

import java.util.UUID;

/*
 * Owner: Rayen M. (Delivery Service).
 * CONTRACT PROPOSAL - delivery-service has no controller yet; to be confirmed with Rayen M. (see CONTRACTS.md).
 */
@FeignClient(name = "delivery-service", url = "${clients.delivery.url:}")
public interface DeliveryClient {

    @GetMapping("/api/deliveries/order/{orderId}")
    LivraisonDto getLivraisonParCommande(@PathVariable("orderId") UUID orderId);
}

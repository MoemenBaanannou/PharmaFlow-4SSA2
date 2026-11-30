package tn.esprit.pharmflow.claimsreturnsservice.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tn.esprit.pharmflow.claimsreturnsservice.client.dto.LotDto;

/*
 * Owner: Moemen (Inventory Service).
 * CONTRACT PROPOSAL - inventory-service has no controller yet; to be confirmed with Moemen (see CONTRACTS.md).
 */
@FeignClient(name = "inventory-service", url = "${clients.inventory.url:}")
public interface InventoryClient {

    @GetMapping("/api/inventory/lots/{lotNumber}")
    LotDto getLot(@PathVariable("lotNumber") String lotNumber);
}

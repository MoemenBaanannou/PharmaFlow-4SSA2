package tn.pharmaflow.supplier_service.client;

import java.util.UUID;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tn.pharmaflow.supplier_service.config.InventoryFeignConfig;
import tn.pharmaflow.supplier_service.dto.inventory.InventoryMedicamentResponseDTO;

// Cette route est une proposition, aucun Controller Inventory ne l'implemente encore.
@FeignClient(name = "${inventory.service-id:inventory-service}", contextId = "inventory",
        url = "${inventory.url:}", configuration = InventoryFeignConfig.class, primary = false)
public interface InventoryClient {
    @GetMapping(value = "${inventory.medicaments-path:/api/medicaments}/{id}",
            produces = MediaType.APPLICATION_JSON_VALUE)
    InventoryMedicamentResponseDTO consulterMedicament(@PathVariable("id") UUID id);
}

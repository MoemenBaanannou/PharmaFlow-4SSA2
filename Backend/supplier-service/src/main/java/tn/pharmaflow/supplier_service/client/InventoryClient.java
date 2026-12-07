package tn.pharmaflow.supplier_service.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tn.pharmaflow.supplier_service.config.InventoryFeignConfig;

// Contrat reel de Pharmacy Inventory (branche Pharmacy-Inventory-Service) :
// GET /api/medicaments/{id}/exists -> 200 avec true ou false, id de type Long.
@FeignClient(name = "${inventory.service-id:pharmacy-inventory-service}", contextId = "inventory",
        url = "${inventory.url:}", configuration = InventoryFeignConfig.class, primary = false)
public interface InventoryClient {
    @GetMapping(value = "${inventory.medicaments-path:/api/medicaments}/{id}/exists",
            produces = MediaType.APPLICATION_JSON_VALUE)
    Boolean medicamentExiste(@PathVariable("id") Long id);
}

package tn.esprit.pharmaflow.order.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "supplier-service")
public interface SupplierClient {

    @PostMapping("/api/offres/{offreId}/reserver")
    ResponseEntity<Void> reserverQuantite(@PathVariable("offreId") Long offreId,
                                          @RequestParam("quantite") Integer quantite);
}
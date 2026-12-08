package tn.esprit.pharmflow.emergencyservice.client;

import java.util.List;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import tn.esprit.pharmflow.emergencyservice.dto.OffreDisponibleResponse;

@FeignClient(name = "supplier-service")
public interface SupplierClient {

    @GetMapping(value = "/api/suppliers/offers", produces = MediaType.APPLICATION_JSON_VALUE)
    List<OffreDisponibleResponse> findAvailableOffers(
            @RequestParam("medicamentId") Long medicamentId,
            @RequestParam("quantite") Integer quantite);
}

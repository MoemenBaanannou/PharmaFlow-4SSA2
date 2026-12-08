package tn.esprit.pharmflow.emergencyservice.client;

import java.math.BigDecimal;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "order-service")
public interface UrgentOrderClient {

    @PutMapping("/api/orders/urgence/{urgenceId}")
    OrderReference create(@PathVariable("urgenceId") Long urgenceId, @RequestBody OrderRequest request);

    record OrderRequest(Long propositionId, Long pharmacieUserId, Long offreId, Integer quantite,
                        BigDecimal prixUnitaire) {
    }

    record OrderReference(Long id) {
    }
}

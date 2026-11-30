package tn.esprit.pharmflow.claimsreturnsservice.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import tn.esprit.pharmflow.claimsreturnsservice.client.dto.FournisseurVerificationDto;

import java.util.UUID;

/*
 * Owner: Rayen K. (Supplier Service).
 * CONTRACT PROPOSAL - supplier-service has no controller yet; to be confirmed with Rayen K. (see CONTRACTS.md).
 */
@FeignClient(name = "supplier-service", url = "${clients.supplier.url:}")
public interface SupplierClient {

    @GetMapping("/api/suppliers/{id}/verification")
    FournisseurVerificationDto verifierFournisseur(@PathVariable("id") UUID id);
}

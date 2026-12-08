package tn.pharmaflow.supplier_service.client;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "emergency-service")
public interface EmergencyProposalClient {

    @GetMapping("/api/emergencies/{id}")
    EmergencyRequest findRequest(@PathVariable("id") Long id);

    @PostMapping(value = "/api/emergencies/{id}/proposals", consumes = MediaType.APPLICATION_JSON_VALUE)
    ProposalResponse submit(@PathVariable("id") Long id, @RequestBody ProposalRequest proposal);

    @JsonIgnoreProperties(ignoreUnknown = true)
    record EmergencyRequest(Long medicamentId) {
    }

    record ProposalRequest(
            @NotNull @Positive Long fournisseurUserId,
            @NotNull @Positive Integer quantiteProposee,
            @NotNull @Positive @Digits(integer = 15, fraction = 4) BigDecimal prixUnitaire) {
    }

    record ProposalResponse(
            Long id,
            Long demandeUrgenteId,
            Long fournisseurUserId,
            Integer quantiteProposee,
            BigDecimal prixUnitaire,
            String statut) {
    }
}

package tn.pharmaflow.supplier_service.dto.inventory;

import java.util.UUID;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record InventoryErreurResponseDTO(String code, UUID id) {
}

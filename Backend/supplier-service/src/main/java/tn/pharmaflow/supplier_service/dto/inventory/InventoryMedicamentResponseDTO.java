package tn.pharmaflow.supplier_service.dto.inventory;

import java.util.UUID;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

// Contrat provisoire : seul id est requis par Supplier, les autres champs sont ignores.
@JsonIgnoreProperties(ignoreUnknown = true)
public record InventoryMedicamentResponseDTO(UUID id) {
}

package tn.pharmaflow.supplier_service.dto.offre;

import java.util.UUID;

public record DisponibiliteOffreResponseDTO(UUID offreId, Boolean active,
        Integer quantiteDisponible, int quantiteDemandee, boolean disponible) {
}

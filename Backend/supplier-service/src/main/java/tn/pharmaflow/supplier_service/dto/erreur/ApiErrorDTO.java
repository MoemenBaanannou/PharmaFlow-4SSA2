package tn.pharmaflow.supplier_service.dto.erreur;

import java.time.Instant;

public record ApiErrorDTO(Instant timestamp, int status, String error,
        String message, String path) {
}

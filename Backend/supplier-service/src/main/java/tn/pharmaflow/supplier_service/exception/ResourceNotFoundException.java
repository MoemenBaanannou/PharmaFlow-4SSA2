package tn.pharmaflow.supplier_service.exception;

import java.util.UUID;

public class ResourceNotFoundException extends BusinessException {
    public ResourceNotFoundException(String ressource, UUID id) {
        super("RESSOURCE_INTROUVABLE", ressource + " introuvable : " + id);
    }
}

package tn.pharmaflow.supplier_service.service;

import java.util.stream.Collectors;

import jakarta.validation.Validator;
import org.hibernate.Hibernate;
import tn.pharmaflow.supplier_service.exception.BusinessException;

final class ValidationMetier {
    private ValidationMetier() {
    }

    static <T> T requis(T valeur, String nom) {
        if (valeur == null) {
            throw new BusinessException("DONNEES_INVALIDES", nom + " est obligatoire");
        }
        return valeur;
    }

    static <T> void verifier(Validator validator, T entite) {
        // Les contraintes portent sur les champs de l'entite, pas sur ceux du proxy LAZY.
        var violations = validator.validate(Hibernate.unproxy(entite));
        if (!violations.isEmpty()) {
            String message = violations.stream()
                    .map(v -> v.getPropertyPath() + " : " + v.getMessage())
                    .sorted().collect(Collectors.joining("; "));
            throw new BusinessException("DONNEES_INVALIDES", message);
        }
    }
}

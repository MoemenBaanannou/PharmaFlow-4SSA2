package tn.pharmaflow.supplier_service.service;

import java.util.function.Supplier;

import jakarta.persistence.OptimisticLockException;
import org.springframework.dao.ConcurrencyFailureException;
import tn.pharmaflow.supplier_service.exception.ConflitConcurrenceException;

final class ConcurrenceMetier {
    private ConcurrenceMetier() {
    }

    static <T> T executer(Supplier<T> operation) {
        try {
            return operation.get();
        } catch (ConcurrencyFailureException | OptimisticLockException exception) {
            throw new ConflitConcurrenceException(exception);
        }
    }
}

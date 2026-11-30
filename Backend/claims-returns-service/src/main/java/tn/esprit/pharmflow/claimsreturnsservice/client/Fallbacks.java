package tn.esprit.pharmflow.claimsreturnsservice.client;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import tn.esprit.pharmflow.claimsreturnsservice.exception.CircuitOuvertException;
import tn.esprit.pharmflow.claimsreturnsservice.exception.ConflitDistantException;
import tn.esprit.pharmflow.claimsreturnsservice.exception.RessourceDistanteIntrouvableException;
import tn.esprit.pharmflow.claimsreturnsservice.exception.ServiceIndisponibleException;

/**
 * Shared fallback logic: a business answer (404/409) is passed through unchanged,
 * any technical failure becomes a 503 "try again later". A check is never silently skipped.
 */
final class Fallbacks {

    private Fallbacks() {
    }

    static RuntimeException toException(String service, Throwable t) {
        if (t instanceof RessourceDistanteIntrouvableException || t instanceof ConflitDistantException) {
            return (RuntimeException) t;
        }
        if (t instanceof CallNotPermittedException) {
            return new CircuitOuvertException("Service " + service + " unavailable (circuit open), try again later");
        }
        return new ServiceIndisponibleException("Service " + service + " unavailable, try again later");
    }
}

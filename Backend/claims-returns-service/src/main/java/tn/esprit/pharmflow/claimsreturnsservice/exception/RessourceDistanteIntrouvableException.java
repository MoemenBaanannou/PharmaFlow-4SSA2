package tn.esprit.pharmflow.claimsreturnsservice.exception;

/** A remote service answered 404. One subclass per remote resource. HTTP 404. */
public abstract class RessourceDistanteIntrouvableException extends RuntimeException {

    protected RessourceDistanteIntrouvableException(String message) {
        super(message);
    }
}

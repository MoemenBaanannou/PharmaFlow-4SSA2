package tn.esprit.pharmflow.claimsreturnsservice.exception;

/** A local resource (claim, line, return...) does not exist. HTTP 404. */
public class RessourceIntrouvableException extends RuntimeException {

    public RessourceIntrouvableException(String message) {
        super(message);
    }
}

package tn.esprit.pharmflow.claimsreturnsservice.exception;

/** A business rule is violated (deadline, quantity cap...). HTTP 409. */
public class RegleMetierException extends RuntimeException {

    public RegleMetierException(String message) {
        super(message);
    }
}

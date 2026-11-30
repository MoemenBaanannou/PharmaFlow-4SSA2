package tn.esprit.pharmflow.claimsreturnsservice.exception;

/** The caller is authenticated but this resource is not theirs. HTTP 403. */
public class AccesRefuseException extends RuntimeException {

    public AccesRefuseException(String message) {
        super(message);
    }
}

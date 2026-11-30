package tn.esprit.pharmflow.claimsreturnsservice.exception;

/** A remote service is down, timed out or answered 5xx. HTTP 503. */
public class ServiceIndisponibleException extends RuntimeException {

    public ServiceIndisponibleException(String message) {
        super(message);
    }
}

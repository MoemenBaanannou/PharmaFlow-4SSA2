package tn.esprit.pharmflow.claimsreturnsservice.exception;

/** The circuit breaker is open: the call was not even attempted. HTTP 503. */
public class CircuitOuvertException extends ServiceIndisponibleException {

    public CircuitOuvertException(String message) {
        super(message);
    }
}

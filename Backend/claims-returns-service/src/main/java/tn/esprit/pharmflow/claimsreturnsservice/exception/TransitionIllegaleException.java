package tn.esprit.pharmflow.claimsreturnsservice.exception;

/** The claim state machine refuses this transition. HTTP 409. */
public class TransitionIllegaleException extends RegleMetierException {

    public TransitionIllegaleException(String message) {
        super(message);
    }
}

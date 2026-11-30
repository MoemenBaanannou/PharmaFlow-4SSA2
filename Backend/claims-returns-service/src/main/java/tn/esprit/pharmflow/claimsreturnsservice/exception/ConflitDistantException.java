package tn.esprit.pharmflow.claimsreturnsservice.exception;

/** A remote service answered 409 (business conflict on its side). HTTP 409. */
public class ConflitDistantException extends RuntimeException {

    public ConflitDistantException(String message) {
        super(message);
    }
}

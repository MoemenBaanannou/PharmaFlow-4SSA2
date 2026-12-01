package tn.pharmaflow.supplier_service.exception;

public class ConflitConcurrenceException extends BusinessException {
    public ConflitConcurrenceException() {
        super("CONFLIT_CONCURRENCE", "Les donnees ont change. Relire puis reessayer la demande.");
    }

    public ConflitConcurrenceException(Throwable cause) {
        super("CONFLIT_CONCURRENCE", "Les donnees ont change. Relire puis reessayer la demande.", cause);
    }
}

package tn.pharmaflow.supplier_service.enums;

public enum StatutReservation {
    ACTIVE,
    CONFIRMEE,
    LIBEREE,
    EXPIREE;

    public boolean peutTransitionnerVers(StatutReservation cible) {
        return this == ACTIVE
                && (cible == CONFIRMEE || cible == LIBEREE || cible == EXPIREE);
    }
}

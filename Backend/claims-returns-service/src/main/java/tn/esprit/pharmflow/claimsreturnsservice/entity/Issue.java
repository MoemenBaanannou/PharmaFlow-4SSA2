package tn.esprit.pharmflow.claimsreturnsservice.entity;

/** Outcome of an accepted claim line. */
public enum Issue {
    REMPLACEMENT(false, true, false),
    AVOIR(false, false, true),
    RETOUR_REMPLACEMENT(true, true, false),
    RETOUR_AVOIR(true, false, true);

    private final boolean avecRetour;
    private final boolean avecRemplacement;
    private final boolean avecAvoir;

    Issue(boolean avecRetour, boolean avecRemplacement, boolean avecAvoir) {
        this.avecRetour = avecRetour;
        this.avecRemplacement = avecRemplacement;
        this.avecAvoir = avecAvoir;
    }

    public boolean avecRetour() { return avecRetour; }

    public boolean avecRemplacement() { return avecRemplacement; }

    public boolean avecAvoir() { return avecAvoir; }

    /** Same return behaviour, but a credit note instead of a replacement (used when Order refuses). */
    public Issue versionAvoir() {
        return avecRetour ? RETOUR_AVOIR : AVOIR;
    }
}

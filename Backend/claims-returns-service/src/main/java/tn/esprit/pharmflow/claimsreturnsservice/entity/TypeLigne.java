package tn.esprit.pharmflow.claimsreturnsservice.entity;

public enum TypeLigne {
    ENDOMMAGE(Issue.RETOUR_REMPLACEMENT),
    MANQUANT(Issue.REMPLACEMENT),
    ERREUR_PRODUIT(Issue.RETOUR_REMPLACEMENT),
    PEREMPTION_PROCHE(Issue.AVOIR),
    RAPPEL_LOT(Issue.RETOUR_AVOIR);

    private final Issue issueParDefaut;

    TypeLigne(Issue issueParDefaut) {
        this.issueParDefaut = issueParDefaut;
    }

    public Issue issueParDefaut() {
        return issueParDefaut;
    }

    /** A missing product cannot be sent back: no outcome with a return. */
    public boolean autorise(Issue issue) {
        return this != MANQUANT || !issue.avecRetour();
    }

    /** Only these goods may be destroyed on site instead of being sent back. */
    public boolean destructionAutorisee() {
        return this == PEREMPTION_PROCHE || this == RAPPEL_LOT;
    }
}

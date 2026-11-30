package tn.esprit.pharmflow.claimsreturnsservice.entity;

import java.util.EnumSet;
import java.util.Set;

/**
 * Claim life cycle. This enum is the single place where legal transitions are defined.
 *
 * <pre>
 * BROUILLON -> SOUMISE -> EN_COURS -> ACCEPTEE / PARTIELLEMENT_ACCEPTEE / REFUSEE -> CLOTUREE
 *                                       (contest, once) -> EN_LITIGE -> admin decision (final)
 * BROUILLON / SOUMISE -> ANNULEE
 * </pre>
 */
public enum StatutReclamation {
    BROUILLON,
    SOUMISE,
    EN_COURS,
    ACCEPTEE,
    PARTIELLEMENT_ACCEPTEE,
    REFUSEE,
    EN_LITIGE,
    CLOTUREE,
    ANNULEE;

    public Set<StatutReclamation> transitionsAutorisees() {
        return switch (this) {
            case BROUILLON -> EnumSet.of(SOUMISE, ANNULEE);
            // SOUMISE -> ACCEPTEE: every line was accepted automatically.
            // SOUMISE/EN_COURS -> EN_LITIGE: the supplier did not answer in time.
            case SOUMISE -> EnumSet.of(EN_COURS, ACCEPTEE, ANNULEE, EN_LITIGE);
            case EN_COURS -> EnumSet.of(ACCEPTEE, PARTIELLEMENT_ACCEPTEE, REFUSEE, EN_LITIGE);
            case ACCEPTEE -> EnumSet.of(CLOTUREE);
            case PARTIELLEMENT_ACCEPTEE, REFUSEE -> EnumSet.of(EN_LITIGE, CLOTUREE);
            case EN_LITIGE -> EnumSet.of(ACCEPTEE, PARTIELLEMENT_ACCEPTEE, REFUSEE);
            case CLOTUREE, ANNULEE -> EnumSet.noneOf(StatutReclamation.class);
        };
    }

    public boolean peutPasserA(StatutReclamation cible) {
        return transitionsAutorisees().contains(cible);
    }

    /** A claim in one of these states no longer blocks a new claim on the same order. */
    public static final Set<StatutReclamation> STATUTS_FERMES = EnumSet.of(CLOTUREE, ANNULEE);
}

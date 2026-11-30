package tn.esprit.pharmflow.claimsreturnsservice.entity;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tn.esprit.pharmflow.claimsreturnsservice.exception.TransitionIllegaleException;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StatutReclamationTest {

    @ParameterizedTest
    @CsvSource({
            "BROUILLON,SOUMISE", "BROUILLON,ANNULEE", "SOUMISE,EN_COURS", "SOUMISE,ANNULEE", "SOUMISE,ACCEPTEE",
            "SOUMISE,EN_LITIGE", "EN_COURS,PARTIELLEMENT_ACCEPTEE", "REFUSEE,EN_LITIGE",
            "PARTIELLEMENT_ACCEPTEE,EN_LITIGE", "EN_LITIGE,ACCEPTEE", "ACCEPTEE,CLOTUREE"
    })
    void legalTransitions(StatutReclamation from, StatutReclamation to) {
        assertThat(from.peutPasserA(to)).isTrue();
    }

    @ParameterizedTest
    @CsvSource({
            "BROUILLON,EN_COURS", "EN_COURS,ANNULEE", "ACCEPTEE,EN_LITIGE", "CLOTUREE,EN_COURS",
            "ANNULEE,SOUMISE", "EN_LITIGE,CLOTUREE", "SOUMISE,REFUSEE"
    })
    void illegalTransitions(StatutReclamation from, StatutReclamation to) {
        assertThat(from.peutPasserA(to)).isFalse();
    }

    @Test
    void illegalTransitionThrowsAndWritesNoHistory() {
        Reclamation r = new Reclamation();
        r.setStatut(StatutReclamation.CLOTUREE);

        assertThatThrownBy(() -> r.transitionVers(StatutReclamation.EN_COURS, "u", null, LocalDateTime.now()))
                .isInstanceOf(TransitionIllegaleException.class);
        assertThat(r.getHistorique()).isEmpty();
    }

    @Test
    void legalTransitionWritesHistory() {
        Reclamation r = new Reclamation();

        r.transitionVers(StatutReclamation.SOUMISE, "PHARMACIEN:p1", "ok", LocalDateTime.now());

        assertThat(r.getStatut()).isEqualTo(StatutReclamation.SOUMISE);
        assertThat(r.getHistorique()).singleElement()
                .satisfies(h -> {
                    assertThat(h.getAncienStatut()).isEqualTo(StatutReclamation.BROUILLON);
                    assertThat(h.getNouveauStatut()).isEqualTo(StatutReclamation.SOUMISE);
                    assertThat(h.getAuteur()).isEqualTo("PHARMACIEN:p1");
                });
    }
}

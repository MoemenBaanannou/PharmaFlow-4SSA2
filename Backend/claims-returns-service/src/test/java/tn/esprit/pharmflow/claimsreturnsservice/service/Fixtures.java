package tn.esprit.pharmflow.claimsreturnsservice.service;

import tn.esprit.pharmflow.claimsreturnsservice.config.ClaimsProperties;
import tn.esprit.pharmflow.claimsreturnsservice.entity.*;
import tn.esprit.pharmflow.claimsreturnsservice.security.CurrentUser;
import tn.esprit.pharmflow.claimsreturnsservice.security.Role;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;

/** Shared test data. "Now" is frozen; the delivery was received 2 days before. */
final class Fixtures {

    static final LocalDateTime NOW = LocalDateTime.of(2026, 3, 10, 10, 0);
    static final LocalDateTime RECEPTION = NOW.minusDays(2);
    static final BigDecimal PRIX = new BigDecimal("2.500");

    static final UUID RECLAMATION_ID = uuid(1);
    static final UUID COMMANDE_ID = uuid(2);
    static final UUID PHARMACIE_ID = uuid(10);
    static final UUID FOURNISSEUR_ID = uuid(20);
    static final UUID MEDICAMENT_ID = uuid(30);

    static final CurrentUser PHARMACIEN = new CurrentUser("p1", Role.PHARMACIEN, PHARMACIE_ID, null);
    static final CurrentUser AUTRE_PHARMACIEN = new CurrentUser("p2", Role.PHARMACIEN, uuid(99), null);
    static final CurrentUser FOURNISSEUR = new CurrentUser("f1", Role.FOURNISSEUR, null, FOURNISSEUR_ID);
    static final CurrentUser AUTRE_FOURNISSEUR = new CurrentUser("f2", Role.FOURNISSEUR, null, uuid(77));
    static final CurrentUser ADMIN = new CurrentUser("a1", Role.ADMIN, null, null);

    private Fixtures() {
    }

    static UUID uuid(int n) {
        return new UUID(0L, n);
    }

    /** Id of claim line number n. */
    static UUID ligneId(int n) {
        return uuid(100 + n);
    }

    /** Id of the order line referenced by claim line number n. */
    static UUID ligneCommandeId(int n) {
        return uuid(1000 + n);
    }

    static Clock clock() {
        return clockAt(NOW);
    }

    static Clock clockAt(LocalDateTime instant) {
        ZoneId zone = ZoneId.systemDefault();
        return Clock.fixed(instant.atZone(zone).toInstant(), zone);
    }

    static ClaimsProperties properties() {
        return new ClaimsProperties(7, 48, 3, 3, 15,
                new ClaimsProperties.Remplacement(10),
                new ClaimsProperties.Security(false, "pharmacie_id", "fournisseur_id"));
    }

    static Reclamation reclamation(StatutReclamation statut) {
        Reclamation r = new Reclamation();
        r.setId(RECLAMATION_ID);
        r.setReference("REC-2026-0001");
        r.setCommandeId(COMMANDE_ID);
        r.setLivraisonId("LIV-1");
        r.setPharmacieId(PHARMACIE_ID);
        r.setFournisseurId(FOURNISSEUR_ID);
        r.setDateReception(RECEPTION);
        r.setStatut(statut);
        return r;
    }

    static LigneReclamation ligne(Reclamation r, int n, TypeLigne type, int quantite) {
        LigneReclamation l = new LigneReclamation();
        l.setId(ligneId(n));
        l.setLigneCommandeId(ligneCommandeId(n));
        l.setMedicamentId(MEDICAMENT_ID);
        l.setNumeroLot("LOT-A");
        l.setType(type);
        l.setQuantiteReclamee(quantite);
        l.setPrixUnitaire(PRIX);
        l.setIssue(type.issueParDefaut());
        r.ajouterLigne(l);
        return l;
    }

    /** A line accepted for qa units, with the given outcome. */
    static LigneReclamation ligneAcceptee(Reclamation r, int n, TypeLigne type, int quantite, int qa, Issue issue) {
        LigneReclamation l = ligne(r, n, type, quantite);
        l.appliquerDecision(qa, null);
        l.setIssue(issue);
        return l;
    }
}

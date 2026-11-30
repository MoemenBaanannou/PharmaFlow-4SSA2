package tn.esprit.pharmflow.claimsreturnsservice.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import tn.esprit.pharmflow.claimsreturnsservice.exception.RessourceIntrouvableException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Return authorization (class diagram): one per claim, grouping every line whose outcome includes a return.
 * The driver collects all the goods in one pickup; Delivery references it via autorisationRetourIdExterne.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
public class AutorisationRetour {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    private Reclamation reclamation;

    @Column(unique = true)
    private String reference;

    @Enumerated(EnumType.STRING)
    private ModeRetour modeRetour;

    @Enumerated(EnumType.STRING)
    private StatutRetour statut = StatutRetour.RETOUR_ACCEPTE;

    /** Hand-over deadline. */
    private LocalDate dateLimite;

    /** Delivery that picks the goods up, when Delivery tells us (optional). */
    private String livraisonRetourId;

    /** Set by the overdue scheduler so the admin is alerted only once. */
    private boolean enRetard;

    private LocalDateTime dateAcceptation;
    private LocalDateTime dateRemise;
    private LocalDateTime dateReception;
    private LocalDateTime dateVerification;

    @OneToMany(mappedBy = "autorisation", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<LigneRetour> lignes = new ArrayList<>();

    public void ajouterLigne(LigneRetour ligne) {
        ligne.setAutorisation(this);
        lignes.add(ligne);
    }

    public LigneRetour ligne(UUID ligneRetourId) {
        return lignes.stream()
                .filter(l -> ligneRetourId.equals(l.getId()))
                .findFirst()
                .orElseThrow(() -> new RessourceIntrouvableException(
                        "Return line " + ligneRetourId + " not found in " + reference));
    }

    /** Lines that physically travel back (destroyed lines stay at the pharmacy). */
    public List<LigneRetour> lignesAExpedier() {
        return lignes.stream().filter(l -> !l.isDetruite()).toList();
    }

    public boolean estTerminee() {
        return statut == StatutRetour.VERIFIE_CONFORME
                || statut == StatutRetour.VERIFIE_NON_CONFORME
                || statut == StatutRetour.DETRUIT;
    }
}

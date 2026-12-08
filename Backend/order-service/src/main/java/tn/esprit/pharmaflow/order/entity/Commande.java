package tn.esprit.pharmaflow.order.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "commandes")
public class Commande {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Identifiant externe uniquement (pas d'entité d'acteur gérée par le service User)
    @NotNull
    @Column(name = "pharmacie_user_id", nullable = false)
    private Long pharmacieUserId;

    @Column(name = "urgence_id")
    private Long urgenceId;

    @Column(name = "urgence_acceptation_id", unique = true, updatable = false)
    private Long urgenceAcceptationId;

    @Column(name = "proposition_urgente_id", updatable = false)
    private Long propositionUrgenteId;

    @Column(name = "date_creation", nullable = false)
    private LocalDateTime dateCreation = LocalDateTime.now();

    @Column(nullable = false, length = 30)
    private String statut = "EN_ATTENTE";

    @Column(name = "montant_total", nullable = false, precision = 29, scale = 4)
    private BigDecimal montantTotal = BigDecimal.ZERO;

    @OneToMany(mappedBy = "commande", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<LigneCommande> lignes = new ArrayList<>();

    public Commande() {
    }

    public void addLigne(LigneCommande ligne) {
        lignes.add(ligne);
        ligne.setCommande(this);
        recalculerMontantTotal();
    }

    public void removeLigne(LigneCommande ligne) {
        lignes.remove(ligne);
        ligne.setCommande(null);
        recalculerMontantTotal();
    }

    public void recalculerMontantTotal() {
        this.montantTotal = lignes.stream()
                .map(l -> l.getPrixUnitaire().multiply(BigDecimal.valueOf(l.getQuantite())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getPharmacieUserId() {
        return pharmacieUserId;
    }

    public void setPharmacieUserId(Long pharmacieUserId) {
        this.pharmacieUserId = pharmacieUserId;
    }

    public Long getUrgenceId() {
        return urgenceId;
    }

    public void setUrgenceId(Long urgenceId) {
        this.urgenceId = urgenceId;
    }

    public void lierPropositionUrgente(Long urgenceId, Long propositionId) {
        this.urgenceId = urgenceId;
        this.urgenceAcceptationId = urgenceId;
        this.propositionUrgenteId = propositionId;
    }

    public Long getPropositionUrgenteId() {
        return propositionUrgenteId;
    }

    public LocalDateTime getDateCreation() {
        return dateCreation;
    }

    public void setDateCreation(LocalDateTime dateCreation) {
        this.dateCreation = dateCreation;
    }

    public String getStatut() {
        return statut;
    }

    public void setStatut(String statut) {
        this.statut = statut;
    }

    public BigDecimal getMontantTotal() {
        return montantTotal;
    }

    public void setMontantTotal(BigDecimal montantTotal) {
        this.montantTotal = montantTotal;
    }

    public List<LigneCommande> getLignes() {
        return lignes;
    }

    public void setLignes(List<LigneCommande> lignes) {
        this.lignes.clear();
        if (lignes != null) {
            lignes.forEach(this::addLigne);
        } else {
            recalculerMontantTotal();
        }
    }
}
package tn.esprit.pharmflow.userservice;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "utilisateurs")
public class Utilisateur {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nom;

    @Column(nullable = false, unique = true, length = 254)
    private String email;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private RoleUtilisateur role;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private StatutUtilisateur statut;

    @Column(nullable = false)
    private boolean supprime;

    @Column(length = 32)
    private String pharmacieId;

    @Column(length = 255)
    private String passwordHash;

    protected Utilisateur() {
    }

    Utilisateur(String nom, String email, RoleUtilisateur role, StatutUtilisateur statut) {
        update(nom, email, role, statut);
    }

    void update(String nom, String email, RoleUtilisateur role, StatutUtilisateur statut) {
        this.nom = nom;
        this.email = email;
        this.role = role;
        this.statut = statut;
    }

    void setPharmacieId(String pharmacieId) {
        this.pharmacieId = pharmacieId;
    }

    void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    String getPasswordHash() { return passwordHash; }

    public String getPharmacieId() { return pharmacieId; }

    void changeStatus(StatutUtilisateur statut) {
        this.statut = statut;
    }

    void delete() {
        supprime = true;
        statut = StatutUtilisateur.INACTIF;
    }

    public Long getId() { return id; }
    public String getNom() { return nom; }
    public String getEmail() { return email; }
    public RoleUtilisateur getRole() { return role; }
    public StatutUtilisateur getStatut() { return statut; }
}

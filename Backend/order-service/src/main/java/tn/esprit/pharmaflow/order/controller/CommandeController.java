package tn.esprit.pharmaflow.order.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.pharmaflow.order.entity.Commande;
import tn.esprit.pharmaflow.order.entity.LigneCommande;
import tn.esprit.pharmaflow.order.service.CommandeService;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/orders")
public class CommandeController {

    private final CommandeService commandeService;

    public CommandeController(CommandeService commandeService) {
        this.commandeService = commandeService;
    }

    @PostMapping
    public ResponseEntity<Commande> creerCommande(@Valid @RequestBody Commande commande) {
        return ResponseEntity.status(HttpStatus.CREATED).body(commandeService.creerCommande(commande));
    }

    // Endpoint REST entrant consommé par Emergency Service pour créer une commande urgente
    @PostMapping("/urgence")
    public ResponseEntity<Commande> creerCommandeUrgente(@Valid @RequestBody Commande commande) {
        commande.setStatut("URGENTE");
        return ResponseEntity.status(HttpStatus.CREATED).body(commandeService.creerCommande(commande));
    }

    @GetMapping
    public ResponseEntity<List<Commande>> getAllCommandes() {
        return ResponseEntity.ok(commandeService.getAllCommandes());
    }

    @GetMapping("/{id}")
    public ResponseEntity<Commande> getCommandeById(@PathVariable Long id) {
        return ResponseEntity.ok(commandeService.getCommandeById(id));
    }

    @PatchMapping("/{id}/statut")
    public ResponseEntity<Commande> updateStatut(
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        String nouveauStatut = body.get("statut");
        return ResponseEntity.ok(commandeService.updateStatut(id, nouveauStatut));
    }

    @PostMapping("/{id}/confirmer")
    public ResponseEntity<Commande> confirmerCommande(@PathVariable Long id) {
        return ResponseEntity.ok(commandeService.confirmerCommande(id));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCommande(@PathVariable Long id) {
        commandeService.deleteCommande(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{commandeId}/lignes")
    public ResponseEntity<List<LigneCommande>> getLignesParCommande(@PathVariable Long commandeId) {
        return ResponseEntity.ok(commandeService.getLignesParCommande(commandeId));
    }

    @PostMapping("/{commandeId}/lignes")
    public ResponseEntity<Commande> ajouterLigne(
            @PathVariable Long commandeId,
            @Valid @RequestBody LigneCommande ligne) {
        return ResponseEntity.status(HttpStatus.CREATED).body(commandeService.ajouterLigne(commandeId, ligne));
    }

    @PutMapping("/{commandeId}/lignes/{ligneId}")
    public ResponseEntity<Commande> modifierLigne(
            @PathVariable Long commandeId,
            @PathVariable Long ligneId,
            @Valid @RequestBody LigneCommande ligne) {
        return ResponseEntity.ok(commandeService.modifierLigne(commandeId, ligneId, ligne));
    }

    @DeleteMapping("/{commandeId}/lignes/{ligneId}")
    public ResponseEntity<Commande> supprimerLigne(
            @PathVariable Long commandeId,
            @PathVariable Long ligneId) {
        return ResponseEntity.ok(commandeService.supprimerLigne(commandeId, ligneId));
    }
}
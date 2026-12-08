package tn.esprit.pharmaflow.order.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.pharmaflow.order.entity.LigneCommande;
import tn.esprit.pharmaflow.order.repository.LigneCommandeRepository;

import java.util.List;

@RestController
@RequestMapping("/api/orders/lignes-commande")
public class LigneCommandeController {

    private final LigneCommandeRepository ligneCommandeRepository;

    public LigneCommandeController(LigneCommandeRepository ligneCommandeRepository) {
        this.ligneCommandeRepository = ligneCommandeRepository;
    }

    @GetMapping
    public ResponseEntity<List<LigneCommande>> getAllLignes() {
        return ResponseEntity.ok(ligneCommandeRepository.findAll());
    }

    @GetMapping("/{ligneId}")
    public ResponseEntity<LigneCommande> getLigneById(@PathVariable Long ligneId) {
        LigneCommande ligne = ligneCommandeRepository.findById(ligneId)
                .orElseThrow(() -> new RuntimeException("LigneCommande introuvable avec l'id : " + ligneId));
        return ResponseEntity.ok(ligne);
    }
}
package tn.pharmaflow.supplier_service.controller;

import java.net.URI;
import java.security.Principal;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.pharmaflow.supplier_service.dto.offre.DisponibiliteOffreResponseDTO;
import tn.pharmaflow.supplier_service.dto.offre.OffreProduitRequestDTO;
import tn.pharmaflow.supplier_service.dto.offre.OffreProduitResponseDTO;
import tn.pharmaflow.supplier_service.dto.offre.OffreProduitUpdateDTO;
import tn.pharmaflow.supplier_service.service.api.OffreProduitApiService;
import tn.pharmaflow.supplier_service.web.IdentiteRequete;
import tn.pharmaflow.supplier_service.web.VersionHttp;
import tn.pharmaflow.supplier_service.dto.reservation.ReservationOffreCreationDTO;
import tn.pharmaflow.supplier_service.dto.reservation.ReservationOffreRequestDTO;
import tn.pharmaflow.supplier_service.dto.reservation.ReservationOffreResponseDTO;
import tn.pharmaflow.supplier_service.service.api.ReservationOffreApiService;

@RestController
@RequestMapping("/api/offres")
public class OffreProduitController {
    private final OffreProduitApiService api;
    private final IdentiteRequete identites;
    private final ReservationOffreApiService reservations;

    public OffreProduitController(OffreProduitApiService api, IdentiteRequete identites,
            ReservationOffreApiService reservations) {
        this.api = api;
        this.identites = identites;
        this.reservations = reservations;
    }

    @PostMapping("/{id}/reservations")
    public ResponseEntity<ReservationOffreResponseDTO> reserver(@PathVariable UUID id,
            @Valid @RequestBody ReservationOffreCreationDTO requete, Principal principal) {
        identites.exigerAuthentification(principal);
        var reponse = reservations.creer(new ReservationOffreRequestDTO(id, requete.commandeIdExterne(),
                requete.quantite(), requete.cleIdempotence(), requete.expireLe()));
        return ResponseEntity.created(URI.create("/api/reservations/" + reponse.id())).body(reponse);
    }

    @GetMapping
    public List<OffreProduitResponseDTO> lister(@RequestParam(defaultValue = "false") boolean actives) {
        return api.lister(actives);
    }

    @GetMapping("/{id}")
    public ResponseEntity<OffreProduitResponseDTO> consulter(@PathVariable UUID id) {
        var reponse = api.consulter(id);
        return ResponseEntity.ok().eTag(reponse.etag()).body(reponse.contenu());
    }

    @GetMapping("/fournisseur/{fournisseurUserId}")
    public List<OffreProduitResponseDTO> parFournisseur(@PathVariable UUID fournisseurUserId) {
        return api.parFournisseur(fournisseurUserId);
    }

    @GetMapping("/medicament/{medicamentIdExterne}")
    public List<OffreProduitResponseDTO> parMedicament(@PathVariable UUID medicamentIdExterne) {
        return api.parMedicament(medicamentIdExterne);
    }

    @GetMapping("/{id}/disponibilite")
    public DisponibiliteOffreResponseDTO disponibilite(@PathVariable UUID id,
            @RequestParam(defaultValue = "1") @Positive int quantite) {
        return api.disponibilite(id, quantite);
    }

    @PostMapping
    public ResponseEntity<OffreProduitResponseDTO> creer(@Valid @RequestBody OffreProduitRequestDTO requete,
            Principal principal) {
        var reponse = api.creer(requete, identites.exiger(principal));
        return ResponseEntity.created(URI.create("/api/offres/" + reponse.contenu().id()))
                .eTag(reponse.etag()).body(reponse.contenu());
    }

    @PutMapping("/{id}")
    public ResponseEntity<OffreProduitResponseDTO> modifier(@PathVariable UUID id,
            @Valid @RequestBody OffreProduitUpdateDTO requete,
            @RequestHeader("If-Match") String ifMatch, Principal principal) {
        var reponse = api.modifier(id, identites.exiger(principal), VersionHttp.lire(ifMatch), requete);
        return ResponseEntity.ok().eTag(reponse.etag()).body(reponse.contenu());
    }

    @PatchMapping("/{id}/activation")
    public ResponseEntity<OffreProduitResponseDTO> activer(@PathVariable UUID id,
            @RequestHeader("If-Match") String ifMatch, Principal principal) {
        var reponse = api.activer(id, identites.exiger(principal), VersionHttp.lire(ifMatch));
        return ResponseEntity.ok().eTag(reponse.etag()).body(reponse.contenu());
    }

    @PatchMapping("/{id}/desactivation")
    public ResponseEntity<OffreProduitResponseDTO> desactiver(@PathVariable UUID id,
            @RequestHeader("If-Match") String ifMatch, Principal principal) {
        var reponse = api.desactiver(id, identites.exiger(principal), VersionHttp.lire(ifMatch));
        return ResponseEntity.ok().eTag(reponse.etag()).body(reponse.contenu());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> supprimer(@PathVariable UUID id,
            @RequestHeader("If-Match") String ifMatch, Principal principal) {
        api.supprimer(id, identites.exiger(principal), VersionHttp.lire(ifMatch));
        return ResponseEntity.noContent().build();
    }
}

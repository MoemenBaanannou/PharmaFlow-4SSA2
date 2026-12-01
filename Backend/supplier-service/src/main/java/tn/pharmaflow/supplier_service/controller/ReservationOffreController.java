package tn.pharmaflow.supplier_service.controller;

import java.net.URI;
import java.security.Principal;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import tn.pharmaflow.supplier_service.dto.reservation.ReservationOffreRequestDTO;
import tn.pharmaflow.supplier_service.dto.reservation.ReservationOffreResponseDTO;
import tn.pharmaflow.supplier_service.dto.reservation.ReservationOffreUpdateDTO;
import tn.pharmaflow.supplier_service.service.api.ReservationOffreApiService;
import tn.pharmaflow.supplier_service.web.IdentiteRequete;
import tn.pharmaflow.supplier_service.web.VersionHttp;

@RestController
@RequestMapping("/api/reservations")
public class ReservationOffreController {
    private final ReservationOffreApiService api;
    private final IdentiteRequete identites;

    public ReservationOffreController(ReservationOffreApiService api, IdentiteRequete identites) {
        this.api = api;
        this.identites = identites;
    }

    @GetMapping
    public List<ReservationOffreResponseDTO> lister() {
        return api.lister();
    }

    @GetMapping("/{id}")
    public ResponseEntity<ReservationOffreResponseDTO> consulter(@PathVariable UUID id) {
        var reponse = api.consulterVersionnee(id);
        return ResponseEntity.ok().eTag(reponse.etag()).body(reponse.contenu());
    }

    @GetMapping("/commande/{commandeIdExterne}")
    public List<ReservationOffreResponseDTO> parCommande(@PathVariable UUID commandeIdExterne) {
        return api.parCommande(commandeIdExterne);
    }

    @GetMapping("/offre/{offreId}")
    public List<ReservationOffreResponseDTO> parOffre(@PathVariable UUID offreId) {
        return api.parOffre(offreId);
    }

    @PostMapping
    public ResponseEntity<ReservationOffreResponseDTO> creer(
            @Valid @RequestBody ReservationOffreRequestDTO requete, Principal principal) {
        identites.exigerAuthentification(principal);
        var reponse = api.creer(requete);
        return ResponseEntity.created(URI.create("/api/reservations/" + reponse.id())).body(reponse);
    }

    @PostMapping("/{id}/confirmation")
    public ReservationOffreResponseDTO confirmer(@PathVariable UUID id, Principal principal) {
        identites.exigerAuthentification(principal);
        return api.confirmer(id);
    }

    @PostMapping({"/{id}/liberation", "/{id}/liberer"})
    public ReservationOffreResponseDTO liberer(@PathVariable UUID id, Principal principal) {
        identites.exigerAuthentification(principal);
        return api.liberer(id);
    }

    @PutMapping("/{id}")
    public ResponseEntity<ReservationOffreResponseDTO> modifier(@PathVariable UUID id,
            @Valid @RequestBody ReservationOffreUpdateDTO requete,
            @RequestHeader("If-Match") String ifMatch, Principal principal) {
        identites.exigerAuthentification(principal);
        var reponse = api.modifier(id, VersionHttp.lire(ifMatch), requete);
        return ResponseEntity.ok().eTag(reponse.etag()).body(reponse.contenu());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> supprimer(@PathVariable UUID id,
            @RequestHeader("If-Match") String ifMatch, Principal principal) {
        identites.exigerAuthentification(principal);
        api.supprimer(id, VersionHttp.lire(ifMatch));
        return ResponseEntity.noContent().build();
    }
}

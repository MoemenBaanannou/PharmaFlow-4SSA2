package tn.esprit.pharmflow.claimsreturnsservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import tn.esprit.pharmflow.claimsreturnsservice.dto.Requests;
import tn.esprit.pharmflow.claimsreturnsservice.dto.Responses.ReclamationDetail;
import tn.esprit.pharmflow.claimsreturnsservice.dto.Responses.ReclamationResume;
import tn.esprit.pharmflow.claimsreturnsservice.entity.StatutReclamation;
import tn.esprit.pharmflow.claimsreturnsservice.entity.TypeLigne;
import tn.esprit.pharmflow.claimsreturnsservice.service.DecisionService;
import tn.esprit.pharmflow.claimsreturnsservice.service.ReclamationQueryService;
import tn.esprit.pharmflow.claimsreturnsservice.service.ReclamationService;

import java.util.UUID;

/** Claims. The gateway routes /api/claims/** to this service. */
@RestController
@RequestMapping("/api/claims")
@RequiredArgsConstructor
public class ReclamationController {

    private final ReclamationService reclamationService;
    private final DecisionService decisionService;
    private final ReclamationQueryService queryService;

    // ---- pharmacy

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReclamationDetail creer(@Valid @RequestBody Requests.CreerReclamation request) {
        return reclamationService.creer(request);
    }

    @PostMapping("/{id}/lignes")
    @ResponseStatus(HttpStatus.CREATED)
    public ReclamationDetail ajouterLigne(@PathVariable UUID id, @Valid @RequestBody Requests.AjouterLigne request) {
        return reclamationService.ajouterLigne(id, request);
    }

    @DeleteMapping("/{id}/lignes/{ligneId}")
    public ReclamationDetail supprimerLigne(@PathVariable UUID id, @PathVariable UUID ligneId) {
        return reclamationService.supprimerLigne(id, ligneId);
    }

    @PutMapping("/{id}/lignes/{ligneId}/issue")
    public ReclamationDetail changerIssue(@PathVariable UUID id, @PathVariable UUID ligneId,
                                          @Valid @RequestBody Requests.ChangerIssue request) {
        return reclamationService.changerIssue(id, ligneId, request);
    }

    @PostMapping("/{id}/soumettre")
    public ReclamationDetail soumettre(@PathVariable UUID id) {
        return reclamationService.soumettre(id);
    }

    @PostMapping("/{id}/annuler")
    public ReclamationDetail annuler(@PathVariable UUID id) {
        return reclamationService.annuler(id);
    }

    @PostMapping("/{id}/contester")
    public ReclamationDetail contester(@PathVariable UUID id, @Valid @RequestBody Requests.Contestation request) {
        return reclamationService.contester(id, request);
    }

    // ---- supplier

    @PostMapping("/{id}/prise-en-charge")
    public ReclamationDetail prendreEnCharge(@PathVariable UUID id) {
        return decisionService.prendreEnCharge(id);
    }

    @PostMapping("/{id}/decision")
    public ReclamationDetail decider(@PathVariable UUID id, @Valid @RequestBody Requests.Decision request) {
        return decisionService.deciderFournisseur(id, request);
    }

    // ---- admin

    @PostMapping("/{id}/arbitrer")
    public ReclamationDetail arbitrer(@PathVariable UUID id, @Valid @RequestBody Requests.Decision request) {
        return decisionService.arbitrer(id, request);
    }

    // ---- consultation (filtered by the caller's role)

    @GetMapping
    public Page<ReclamationResume> lister(@RequestParam(required = false) StatutReclamation statut,
                                          @RequestParam(required = false) TypeLigne type,
                                          @PageableDefault(size = 20, sort = "dateCreation",
                                                  direction = Sort.Direction.DESC) Pageable pageable) {
        return queryService.lister(statut, type, pageable);
    }

    @GetMapping("/{id}")
    public ReclamationDetail detail(@PathVariable UUID id) {
        return queryService.detail(id);
    }
}

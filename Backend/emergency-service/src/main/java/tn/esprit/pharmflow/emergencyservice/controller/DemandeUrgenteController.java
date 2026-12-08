package tn.esprit.pharmflow.emergencyservice.controller;

import java.net.URI;
import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import tn.esprit.pharmflow.emergencyservice.dto.CreateDemandeUrgenteRequest;
import tn.esprit.pharmflow.emergencyservice.dto.DemandeUrgenteResponse;
import tn.esprit.pharmflow.emergencyservice.dto.OffreDisponibleResponse;
import tn.esprit.pharmflow.emergencyservice.dto.PropositionFournisseurResponse;
import tn.esprit.pharmflow.emergencyservice.dto.UpdateDemandeUrgenteRequest;
import tn.esprit.pharmflow.emergencyservice.service.DemandeUrgenteService;
import tn.esprit.pharmflow.emergencyservice.service.PropositionFournisseurService;

@RestController
@RequestMapping("/api/emergencies")
public class DemandeUrgenteController {

    private final DemandeUrgenteService service;

    private final PropositionFournisseurService proposals;

    public DemandeUrgenteController(DemandeUrgenteService service, PropositionFournisseurService proposals) {
        this.service = service;
        this.proposals = proposals;
    }

    @Operation(summary = "Create an emergency request")
    @ApiResponse(responseCode = "201", description = "Emergency request created")
    @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content)
    @PostMapping
    public ResponseEntity<DemandeUrgenteResponse> create(@Valid @RequestBody CreateDemandeUrgenteRequest request) {
        DemandeUrgenteResponse response = service.create(request);
        URI location = URI.create("/api/emergencies/" + response.id());
        return ResponseEntity.created(location).body(response);
    }

    @Operation(summary = "List emergency requests")
    @GetMapping
    public List<DemandeUrgenteResponse> findAll(@RequestParam(name = "pharmacienUserId", required = false) Long pharmacistId) {
        return service.findAll(pharmacistId);
    }

    @Operation(summary = "List proposals submitted by a supplier")
    @GetMapping("/proposals")
    public List<PropositionFournisseurResponse> findSupplierProposals(@RequestParam("fournisseurUserId") Long supplierId) {
        return proposals.findBySupplier(supplierId);
    }

    @Operation(summary = "Get an emergency request by ID")
    @ApiResponse(responseCode = "200", description = "Emergency request found")
    @ApiResponse(responseCode = "404", description = "Emergency request not found", content = @Content)
    @GetMapping("/{id}")
    public ResponseEntity<DemandeUrgenteResponse> findById(@PathVariable("id") Long id) {
        return ResponseEntity.of(service.findById(id));
    }

    @Operation(summary = "Look up available supplier offers for an emergency request")
    @ApiResponse(responseCode = "200", description = "Available supplier offers")
    @ApiResponse(responseCode = "404", description = "Emergency request not found", content = @Content)
    @ApiResponse(responseCode = "502", description = "Supplier response was unsuccessful or invalid", content = @Content)
    @ApiResponse(responseCode = "503", description = "Supplier service unavailable", content = @Content)
    @GetMapping("/{id}/offers")
    public List<OffreDisponibleResponse> findAvailableOffers(@PathVariable("id") Long id) {
        return service.findAvailableOffers(id);
    }

    @Operation(summary = "Update the medication and quantity of an open emergency request")
    @ApiResponse(responseCode = "200", description = "Emergency request updated")
    @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content)
    @ApiResponse(responseCode = "404", description = "Emergency request not found", content = @Content)
    @ApiResponse(responseCode = "409", description = "Emergency request is no longer open", content = @Content)
    @PutMapping("/{id}")
    public ResponseEntity<DemandeUrgenteResponse> update(
            @PathVariable("id") Long id, @Valid @RequestBody UpdateDemandeUrgenteRequest request) {
        return ResponseEntity.of(service.update(id, request));
    }

    @Operation(summary = "Delete an open emergency request")
    @ApiResponse(responseCode = "204", description = "Emergency request deleted")
    @ApiResponse(responseCode = "404", description = "Emergency request not found", content = @Content)
    @ApiResponse(responseCode = "409", description = "Emergency request is no longer open", content = @Content)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") Long id) {
        return service.delete(id) ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
    }
}

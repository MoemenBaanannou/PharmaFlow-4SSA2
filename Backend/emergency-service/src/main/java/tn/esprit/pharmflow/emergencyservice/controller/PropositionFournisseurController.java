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
import org.springframework.web.bind.annotation.RestController;

import tn.esprit.pharmflow.emergencyservice.dto.CreatePropositionFournisseurRequest;
import tn.esprit.pharmflow.emergencyservice.dto.PropositionFournisseurResponse;
import tn.esprit.pharmflow.emergencyservice.dto.UpdatePropositionFournisseurRequest;
import tn.esprit.pharmflow.emergencyservice.service.PropositionFournisseurService;

@RestController
@RequestMapping("/api/emergencies/{id}/proposals")
public class PropositionFournisseurController {

    private final PropositionFournisseurService service;

    public PropositionFournisseurController(PropositionFournisseurService service) {
        this.service = service;
    }

    @Operation(summary = "Submit a supplier proposal")
    @ApiResponse(responseCode = "201", description = "Supplier proposal created")
    @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content)
    @ApiResponse(responseCode = "404", description = "Emergency request not found", content = @Content)
    @ApiResponse(responseCode = "409", description = "Emergency request is no longer open", content = @Content)
    @PostMapping
    public ResponseEntity<PropositionFournisseurResponse> create(
            @PathVariable("id") Long id, @Valid @RequestBody CreatePropositionFournisseurRequest request) {
        PropositionFournisseurResponse response = service.create(id, request);
        URI location = URI.create("/api/emergencies/" + id + "/proposals/" + response.id());
        return ResponseEntity.created(location).body(response);
    }

    @Operation(summary = "List supplier proposals for an emergency request")
    @ApiResponse(responseCode = "200", description = "Supplier proposals found")
    @ApiResponse(responseCode = "404", description = "Emergency request not found", content = @Content)
    @GetMapping
    public List<PropositionFournisseurResponse> findAll(@PathVariable("id") Long id) {
        return service.findAll(id);
    }

    @Operation(summary = "Get a supplier proposal by ID")
    @ApiResponse(responseCode = "200", description = "Supplier proposal found")
    @ApiResponse(responseCode = "404", description = "Proposal not found under this request", content = @Content)
    @GetMapping("/{proposalId}")
    public PropositionFournisseurResponse findById(
            @PathVariable("id") Long id, @PathVariable("proposalId") Long proposalId) {
        return service.findById(id, proposalId);
    }

    @Operation(summary = "Update the quantity and price of a supplier proposal")
    @ApiResponse(responseCode = "200", description = "Supplier proposal updated")
    @ApiResponse(responseCode = "400", description = "Invalid request", content = @Content)
    @ApiResponse(responseCode = "404", description = "Proposal not found under this request", content = @Content)
    @ApiResponse(responseCode = "409", description = "Emergency request is no longer open", content = @Content)
    @PutMapping("/{proposalId}")
    public PropositionFournisseurResponse update(@PathVariable("id") Long id,
            @PathVariable("proposalId") Long proposalId, @Valid @RequestBody UpdatePropositionFournisseurRequest request) {
        return service.update(id, proposalId, request);
    }

    @Operation(summary = "Delete a supplier proposal")
    @ApiResponse(responseCode = "204", description = "Supplier proposal deleted")
    @ApiResponse(responseCode = "404", description = "Proposal not found under this request", content = @Content)
    @ApiResponse(responseCode = "409", description = "Emergency request is no longer open", content = @Content)
    @DeleteMapping("/{proposalId}")
    public ResponseEntity<Void> delete(@PathVariable("id") Long id, @PathVariable("proposalId") Long proposalId) {
        service.delete(id, proposalId);
        return ResponseEntity.noContent().build();
    }
}

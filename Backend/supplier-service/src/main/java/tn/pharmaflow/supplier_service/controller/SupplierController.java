package tn.pharmaflow.supplier_service.controller;

import java.net.URI;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import tn.pharmaflow.supplier_service.client.EmergencyProposalClient.ProposalRequest;
import tn.pharmaflow.supplier_service.client.EmergencyProposalClient.ProposalResponse;
import tn.pharmaflow.supplier_service.dto.CreateOffreProduitRequest;
import tn.pharmaflow.supplier_service.dto.OffreProduitResponse;
import tn.pharmaflow.supplier_service.dto.UpdateOffreProduitRequest;
import tn.pharmaflow.supplier_service.service.EmergencyProposalService;
import tn.pharmaflow.supplier_service.service.OffreProduitService;

@RestController
@RequestMapping("/api/suppliers")
public class SupplierController {

    private final OffreProduitService offers;
    private final EmergencyProposalService proposals;

    public SupplierController(OffreProduitService offers, EmergencyProposalService proposals) {
        this.offers = offers;
        this.proposals = proposals;
    }

    @PostMapping("/offers")
    public ResponseEntity<OffreProduitResponse> createOffer(@Valid @RequestBody CreateOffreProduitRequest request) {
        OffreProduitResponse offer = offers.create(request);
        return ResponseEntity.created(URI.create("/api/suppliers/offers/" + offer.offreId())).body(offer);
    }

    @GetMapping("/offers")
    public List<OffreProduitResponse> findAvailableOffers(@RequestParam("medicamentId") @Positive Long medicamentId,
            @RequestParam("quantite") @Positive Integer quantite) {
        return offers.findAvailable(medicamentId, quantite);
    }

    @GetMapping("/offers/catalog")
    public List<OffreProduitResponse> getCatalog(@RequestParam("fournisseurUserId") @Positive Long supplierId) {
        return offers.findCatalog(supplierId);
    }

    @GetMapping("/offers/{id}")
    public OffreProduitResponse findOffer(@PathVariable("id") @Positive Long id) {
        return offers.findById(id);
    }

    @PutMapping("/offers/{id}")
    public OffreProduitResponse updateOffer(@PathVariable("id") @Positive Long id,
            @Valid @RequestBody UpdateOffreProduitRequest request) {
        return offers.update(id, request);
    }

    @PatchMapping("/offers/{id}/status")
    public OffreProduitResponse changeOfferStatus(@PathVariable("id") @Positive Long id,
            @Valid @RequestBody OfferStatus request) {
        return offers.changeStatus(id, request.active());
    }

    record OfferStatus(@NotNull Boolean active) {
    }

    @ResponseStatus(HttpStatus.NO_CONTENT)
    @DeleteMapping("/offers/{id}")
    public void deleteOffer(@PathVariable("id") @Positive Long id) {
        offers.delete(id);
    }

    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping("/emergencies/{id}/proposals")
    public ProposalResponse submitProposal(@PathVariable("id") @Positive Long id,
            @Valid @RequestBody ProposalRequest proposal) {
        return proposals.submit(id, proposal);
    }
}

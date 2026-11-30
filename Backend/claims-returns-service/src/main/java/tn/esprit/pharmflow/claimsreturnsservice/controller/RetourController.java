package tn.esprit.pharmflow.claimsreturnsservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import tn.esprit.pharmflow.claimsreturnsservice.dto.Requests;
import tn.esprit.pharmflow.claimsreturnsservice.dto.Responses.AutorisationRetourDto;
import tn.esprit.pharmflow.claimsreturnsservice.service.RetourService;

import java.util.UUID;

/** Return authorizations ({id} = AutorisationRetour id, see the claim detail). */
@RestController
@RequestMapping("/api/claims/returns")
@RequiredArgsConstructor
public class RetourController {

    private final RetourService retourService;

    /** Pharmacy: goods handed to the driver. */
    @PostMapping("/{id}/remise")
    public AutorisationRetourDto remettre(@PathVariable UUID id) {
        return retourService.remettre(id);
    }

    /** Supplier: goods received and counted, line by line. */
    @PostMapping("/{id}/reception")
    public AutorisationRetourDto receptionner(@PathVariable UUID id,
                                              @Valid @RequestBody Requests.ReceptionRetour request) {
        return retourService.receptionner(id, request);
    }

    /** Pharmacy: one line destroyed on site with a certificate. */
    @PostMapping("/{id}/destruction")
    public AutorisationRetourDto detruire(@PathVariable UUID id, @Valid @RequestBody Requests.Destruction request) {
        return retourService.detruire(id, request);
    }
}

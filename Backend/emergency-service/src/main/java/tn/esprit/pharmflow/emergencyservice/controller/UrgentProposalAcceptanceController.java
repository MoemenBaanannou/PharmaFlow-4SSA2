package tn.esprit.pharmflow.emergencyservice.controller;

import java.math.BigDecimal;

import feign.FeignException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import tn.esprit.pharmflow.emergencyservice.client.PharmacistSessionClient;
import tn.esprit.pharmflow.emergencyservice.dto.DemandeUrgenteResponse;
import tn.esprit.pharmflow.emergencyservice.service.AcceptUrgentProposalService;

@RestController
public class UrgentProposalAcceptanceController {

    public static final String ACCEPT_PATH = "/api/users/pharmacists/emergencies/{id}/proposals/{proposalId}/accept";

    private final AcceptUrgentProposalService proposals;
    private final PharmacistSessionClient users;

    UrgentProposalAcceptanceController(AcceptUrgentProposalService proposals, PharmacistSessionClient users) {
        this.proposals = proposals;
        this.users = users;
    }

    @PutMapping(value = ACCEPT_PATH,
            consumes = MediaType.APPLICATION_JSON_VALUE)
    public DemandeUrgenteResponse accept(@PathVariable("id") Long id, @PathVariable("proposalId") Long proposalId,
            @RequestHeader(value = HttpHeaders.COOKIE, required = false) String cookie,
            @Valid @RequestBody ProposalTerms terms) {
        return proposals.accept(id, proposalId, pharmacistId(cookie), terms.quantiteProposee(), terms.prixUnitaire());
    }

    private Long pharmacistId(String cookie) {
        if (cookie == null || cookie.isBlank()) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        try {
            var session = users.pharmacist(cookie);
            if (session == null || session.id() == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
            return session.id();
        } catch (FeignException ex) {
            if (ex.status() == 401 || ex.status() == 403) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Pharmacist session required", ex);
            }
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "User Service is unavailable", ex);
        }
    }

    record ProposalTerms(@NotNull @Positive Integer quantiteProposee,
                         @NotNull @Positive @Digits(integer = 15, fraction = 4) BigDecimal prixUnitaire) {
    }
}

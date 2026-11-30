package tn.esprit.pharmflow.claimsreturnsservice.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.pharmflow.claimsreturnsservice.dto.Responses.AvoirDto;
import tn.esprit.pharmflow.claimsreturnsservice.service.ReclamationQueryService;

import java.util.List;
import java.util.UUID;

/** Credit notes. A pharmacy sees its own, a supplier those it owes, an admin all (or one pharmacy's). */
@RestController
@RequestMapping("/api/claims/credits")
@RequiredArgsConstructor
public class AvoirController {

    private final ReclamationQueryService queryService;

    @GetMapping
    public List<AvoirDto> lister(@RequestParam(required = false) UUID pharmacieId) {
        return queryService.avoirs(pharmacieId);
    }
}

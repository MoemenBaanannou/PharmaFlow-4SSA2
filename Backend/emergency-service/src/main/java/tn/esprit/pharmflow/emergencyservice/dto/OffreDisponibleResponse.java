package tn.esprit.pharmflow.emergencyservice.dto;

import java.math.BigDecimal;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record OffreDisponibleResponse(
        Long offreId,
        Long fournisseurUserId,
        Integer quantiteDisponible,
        BigDecimal prixUnitaire) {
}

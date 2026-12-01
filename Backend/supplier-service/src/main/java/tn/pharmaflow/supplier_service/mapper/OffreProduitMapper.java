package tn.pharmaflow.supplier_service.mapper;

import java.util.UUID;

import org.springframework.stereotype.Component;
import tn.pharmaflow.supplier_service.dto.offre.OffreProduitRequestDTO;
import tn.pharmaflow.supplier_service.dto.offre.OffreProduitResponseDTO;
import tn.pharmaflow.supplier_service.entity.OffreProduit;

@Component
public class OffreProduitMapper {
    public OffreProduit versEntite(OffreProduitRequestDTO requete, UUID fournisseurAuthentifie) {
        return new OffreProduit(requete.medicamentIdExterne(), fournisseurAuthentifie,
                requete.prixUnitaire(), requete.devise(), requete.quantiteDisponible());
    }

    public OffreProduitResponseDTO versResponse(OffreProduit offre) {
        return new OffreProduitResponseDTO(offre.getId(), offre.getMedicamentIdExterne(),
                offre.getFournisseurUserId(), offre.getPrixUnitaire().setScale(4),
                offre.getDevise(), offre.getQuantiteDisponible(), offre.getActive());
    }
}

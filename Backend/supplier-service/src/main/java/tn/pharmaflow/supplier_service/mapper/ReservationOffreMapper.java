package tn.pharmaflow.supplier_service.mapper;

import org.springframework.stereotype.Component;
import tn.pharmaflow.supplier_service.dto.reservation.ReservationOffreResponseDTO;
import tn.pharmaflow.supplier_service.entity.ReservationOffre;

@Component
public class ReservationOffreMapper {
    public ReservationOffreResponseDTO versResponse(ReservationOffre reservation) {
        return new ReservationOffreResponseDTO(reservation.getId(), reservation.getOffre().getId(),
                reservation.getCommandeIdExterne(), reservation.getQuantite(), reservation.getStatut(),
                reservation.getCleIdempotence(), reservation.getExpireLe());
    }
}

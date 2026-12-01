package tn.pharmaflow.supplier_service.repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import tn.pharmaflow.supplier_service.entity.ReservationOffre;
import tn.pharmaflow.supplier_service.enums.StatutReservation;

public interface ReservationOffreRepository extends JpaRepository<ReservationOffre, UUID> {

    Optional<ReservationOffre> findByIdAndSupprimeLeIsNull(UUID id);

    List<ReservationOffre> findBySupprimeLeIsNull();

    List<ReservationOffre> findByCommandeIdExterneAndSupprimeLeIsNull(UUID commandeIdExterne);

    List<ReservationOffre> findByOffre_IdAndSupprimeLeIsNull(UUID offreId);

    List<ReservationOffre> findByOffre_Id(UUID offreId);

    boolean existsByOffre_Id(UUID offreId);

    List<ReservationOffre> findByCommandeIdExterne(UUID commandeIdExterne);

    Optional<ReservationOffre> findByCleIdempotence(String cleIdempotence);

    boolean existsByCleIdempotence(String cleIdempotence);

    List<ReservationOffre> findByStatut(StatutReservation statut);

    List<ReservationOffre> findByStatutAndExpireLeLessThanEqual(
            StatutReservation statut, LocalDateTime dateLimite);
}

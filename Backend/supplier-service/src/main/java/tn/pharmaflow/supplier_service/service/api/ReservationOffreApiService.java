package tn.pharmaflow.supplier_service.service.api;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.pharmaflow.supplier_service.dto.reservation.ReservationOffreRequestDTO;
import tn.pharmaflow.supplier_service.dto.reservation.ReservationOffreResponseDTO;
import tn.pharmaflow.supplier_service.dto.reservation.ReservationOffreUpdateDTO;
import tn.pharmaflow.supplier_service.entity.ReservationOffre;
import tn.pharmaflow.supplier_service.mapper.ReservationOffreMapper;
import tn.pharmaflow.supplier_service.service.ReservationOffreService;
import tn.pharmaflow.supplier_service.web.VersionHttp;

@Service
@Transactional(readOnly = true)
public class ReservationOffreApiService {
    private final ReservationOffreService metier;
    private final ReservationOffreMapper mapper;

    public ReservationOffreApiService(ReservationOffreService metier, ReservationOffreMapper mapper) {
        this.metier = metier;
        this.mapper = mapper;
    }

    public List<ReservationOffreResponseDTO> lister() {
        return metier.listerReservations().stream().map(mapper::versResponse).toList();
    }

    public ReservationOffreResponseDTO consulter(UUID id) {
        return mapper.versResponse(metier.consulterReservation(id));
    }

    public record ReponseReservation(ReservationOffreResponseDTO contenu, String etag) {
    }

    public ReponseReservation consulterVersionnee(UUID id) {
        return reponse(metier.consulterReservation(id));
    }

    @Transactional
    public ReponseReservation modifier(UUID id, long version, ReservationOffreUpdateDTO requete) {
        VersionHttp.verifier(metier.consulterReservation(id).getVersion(), version);
        return reponse(metier.modifierReservation(id, version, requete.quantite()));
    }

    @Transactional
    public void supprimer(UUID id, long version) {
        VersionHttp.verifier(metier.consulterReservation(id).getVersion(), version);
        metier.supprimerReservation(id, version);
    }

    private ReponseReservation reponse(ReservationOffre reservation) {
        return new ReponseReservation(mapper.versResponse(reservation), VersionHttp.etag(reservation.getVersion()));
    }

    public List<ReservationOffreResponseDTO> parCommande(UUID id) {
        return metier.rechercherParCommande(id).stream().map(mapper::versResponse).toList();
    }

    public List<ReservationOffreResponseDTO> parOffre(UUID id) {
        return metier.rechercherParOffre(id).stream().map(mapper::versResponse).toList();
    }

    @Transactional
    public ReservationOffreResponseDTO creer(ReservationOffreRequestDTO requete) {
        return mapper.versResponse(metier.creerReservation(requete.offreId(), requete.commandeIdExterne(),
                requete.quantite(), requete.cleIdempotence(), requete.expireLe()));
    }

    @Transactional
    public ReservationOffreResponseDTO confirmer(UUID id) {
        return mapper.versResponse(metier.confirmerReservation(id));
    }

    @Transactional
    public ReservationOffreResponseDTO liberer(UUID id) {
        return mapper.versResponse(metier.libererReservation(id));
    }
}

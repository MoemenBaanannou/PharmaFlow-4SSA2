package tn.esprit.pharmflow.emergencyservice.service;

import java.util.List;
import java.util.Optional;

import feign.FeignException;
import feign.RetryableException;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import tn.esprit.pharmflow.emergencyservice.client.SupplierClient;
import tn.esprit.pharmflow.emergencyservice.dto.CreateDemandeUrgenteRequest;
import tn.esprit.pharmflow.emergencyservice.dto.DemandeUrgenteResponse;
import tn.esprit.pharmflow.emergencyservice.dto.OffreDisponibleResponse;
import tn.esprit.pharmflow.emergencyservice.dto.UpdateDemandeUrgenteRequest;
import tn.esprit.pharmflow.emergencyservice.entity.DemandeUrgente;
import tn.esprit.pharmflow.emergencyservice.entity.StatutDemandeUrgente;
import tn.esprit.pharmflow.emergencyservice.messaging.UrgenceOuverteEvent;
import tn.esprit.pharmflow.emergencyservice.messaging.UrgenceOuverteOutboxRepository;
import tn.esprit.pharmflow.emergencyservice.repository.DemandeUrgenteRepository;

@Service
public class DemandeUrgenteService {

    private final DemandeUrgenteRepository repository;
    private final UrgenceOuverteOutboxRepository outbox;
    private final SupplierClient supplierClient;

    public DemandeUrgenteService(DemandeUrgenteRepository repository, UrgenceOuverteOutboxRepository outbox,
            SupplierClient supplierClient) {
        this.repository = repository;
        this.outbox = outbox;
        this.supplierClient = supplierClient;
    }

    @Transactional
    public DemandeUrgenteResponse create(CreateDemandeUrgenteRequest request) {
        DemandeUrgente demande = new DemandeUrgente(
                request.medicamentId(), request.pharmacienUserId(), request.quantite());
        DemandeUrgente savedDemande = repository.save(demande);
        outbox.save(new UrgenceOuverteEvent(savedDemande));
        return toResponse(savedDemande);
    }

    public Optional<DemandeUrgenteResponse> findById(Long id) {
        return repository.findById(id).map(DemandeUrgenteService::toResponse);
    }

    public List<DemandeUrgenteResponse> findAll(Long pharmacistId) {
        var requests = pharmacistId == null ? repository.findAll(Sort.by("id"))
                : repository.findAllByPharmacienUserIdOrderById(pharmacistId);
        return requests.stream().map(DemandeUrgenteService::toResponse).toList();
    }

    public List<OffreDisponibleResponse> findAvailableOffers(Long id) {
        DemandeUrgente demande = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Emergency request not found"));
        try {
            List<OffreDisponibleResponse> offers =
                    supplierClient.findAvailableOffers(demande.getMedicamentId(), demande.getQuantite());
            if (offers == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Supplier returned an empty response body");
            }
            return offers;
        } catch (RetryableException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Supplier service is unavailable", ex);
        } catch (FeignException ex) {
            HttpStatus status = ex.status() == 503 ? HttpStatus.SERVICE_UNAVAILABLE : HttpStatus.BAD_GATEWAY;
            throw new ResponseStatusException(status, "Supplier offer lookup failed", ex);
        }
    }

    @Transactional
    public Optional<DemandeUrgenteResponse> update(Long id, UpdateDemandeUrgenteRequest request) {
        return repository.findByIdForUpdate(id).map(demande -> {
            requireOpen(demande);
            demande.updateDetails(request.medicamentId(), request.quantite());
            return toResponse(demande);
        });
    }

    @Transactional
    public boolean delete(Long id) {
        Optional<DemandeUrgente> demande = repository.findByIdForUpdate(id);
        if (demande.isEmpty()) {
            return false;
        }

        DemandeUrgente existing = demande.get();
        requireOpen(existing);
        repository.delete(existing);
        return true;
    }

    private void requireOpen(DemandeUrgente demande) {
        if (demande.getStatut() != StatutDemandeUrgente.OUVERTE || demande.getPropositionRetenueId() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only open emergency requests can be changed");
        }
    }

    static DemandeUrgenteResponse toResponse(DemandeUrgente demande) {
        return new DemandeUrgenteResponse(
                demande.getId(),
                demande.getMedicamentId(),
                demande.getPharmacienUserId(),
                demande.getQuantite(),
                demande.getStatut(),
                demande.getDateCreation(),
                demande.getCommandeId(),
                demande.getPropositionRetenueId());
    }
}

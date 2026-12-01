package tn.esprit.pharmflow.emergencyservice.service;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import tn.esprit.pharmflow.emergencyservice.dto.CreateDemandeUrgenteRequest;
import tn.esprit.pharmflow.emergencyservice.dto.DemandeUrgenteResponse;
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

    public DemandeUrgenteService(DemandeUrgenteRepository repository, UrgenceOuverteOutboxRepository outbox) {
        this.repository = repository;
        this.outbox = outbox;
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
        return repository.findById(id).map(this::toResponse);
    }

    public List<DemandeUrgenteResponse> findAll() {
        return repository.findAll(Sort.by("id")).stream().map(this::toResponse).toList();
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
        if (demande.getStatut() != StatutDemandeUrgente.OUVERTE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only open emergency requests can be changed");
        }
    }

    private DemandeUrgenteResponse toResponse(DemandeUrgente demande) {
        return new DemandeUrgenteResponse(
                demande.getId(),
                demande.getMedicamentId(),
                demande.getPharmacienUserId(),
                demande.getQuantite(),
                demande.getStatut(),
                demande.getDateCreation());
    }
}

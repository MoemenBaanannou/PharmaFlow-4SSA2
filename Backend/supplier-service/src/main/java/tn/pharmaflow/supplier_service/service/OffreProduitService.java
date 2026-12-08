package tn.pharmaflow.supplier_service.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import tn.pharmaflow.supplier_service.dto.CreateOffreProduitRequest;
import tn.pharmaflow.supplier_service.dto.OffreProduitResponse;
import tn.pharmaflow.supplier_service.dto.UpdateOffreProduitRequest;
import tn.pharmaflow.supplier_service.entity.OffreProduit;
import tn.pharmaflow.supplier_service.repository.OffreProduitRepository;

@Service
public class OffreProduitService {

    private final OffreProduitRepository repository;

    public OffreProduitService(OffreProduitRepository repository) {
        this.repository = repository;
    }

    public OffreProduitResponse create(CreateOffreProduitRequest request) {
        OffreProduit offre = new OffreProduit(request.medicamentId(), request.fournisseurUserId(),
                request.quantiteDisponible(), request.prixUnitaire());
        return toResponse(repository.save(offre));
    }

    public List<OffreProduitResponse> findCatalog(Long supplierId) {
        return repository.findByFournisseurUserIdOrderById(supplierId).stream().map(this::toResponse).toList();
    }

    public List<OffreProduitResponse> findAvailable(Long medicamentId, Integer quantite) {
        return repository.findByMedicamentIdAndQuantiteDisponibleGreaterThanEqualAndActiveTrueOrderById(medicamentId, quantite)
                .stream().map(this::toResponse).toList();
    }

    public OffreProduitResponse findById(Long id) {
        return repository.findById(id).map(this::toResponse).orElseThrow(this::offerNotFound);
    }

    @Transactional
    public OffreProduitResponse update(Long id, UpdateOffreProduitRequest request) {
        OffreProduit offre = repository.findByIdForUpdate(id).orElseThrow(this::offerNotFound);
        offre.updateAvailability(request.quantiteDisponible(), request.prixUnitaire());
        return toResponse(offre);
    }

    @Transactional
    public OffreProduitResponse changeStatus(Long id, boolean active) {
        OffreProduit offre = repository.findByIdForUpdate(id).orElseThrow(this::offerNotFound);
        offre.changeStatus(active);
        return toResponse(offre);
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(repository.findByIdForUpdate(id).orElseThrow(this::offerNotFound));
    }

    private ResponseStatusException offerNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Supplier offer not found");
    }

    private OffreProduitResponse toResponse(OffreProduit offre) {
        return new OffreProduitResponse(offre.getId(), offre.getMedicamentId(), offre.getFournisseurUserId(),
                offre.getQuantiteDisponible(), offre.getPrixUnitaire(), offre.isActive());
    }
}

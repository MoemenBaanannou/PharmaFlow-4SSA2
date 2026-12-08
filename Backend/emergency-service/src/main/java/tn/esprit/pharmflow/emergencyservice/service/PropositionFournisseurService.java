package tn.esprit.pharmflow.emergencyservice.service;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import tn.esprit.pharmflow.emergencyservice.dto.CreatePropositionFournisseurRequest;
import tn.esprit.pharmflow.emergencyservice.dto.PropositionFournisseurResponse;
import tn.esprit.pharmflow.emergencyservice.dto.UpdatePropositionFournisseurRequest;
import tn.esprit.pharmflow.emergencyservice.entity.DemandeUrgente;
import tn.esprit.pharmflow.emergencyservice.entity.PropositionFournisseur;
import tn.esprit.pharmflow.emergencyservice.entity.StatutDemandeUrgente;
import tn.esprit.pharmflow.emergencyservice.repository.DemandeUrgenteRepository;
import tn.esprit.pharmflow.emergencyservice.repository.PropositionFournisseurRepository;

@Service
public class PropositionFournisseurService {

    private final DemandeUrgenteRepository demandeRepository;
    private final PropositionFournisseurRepository propositionRepository;

    public PropositionFournisseurService(DemandeUrgenteRepository demandeRepository,
            PropositionFournisseurRepository propositionRepository) {
        this.demandeRepository = demandeRepository;
        this.propositionRepository = propositionRepository;
    }

    @Transactional
    public PropositionFournisseurResponse create(Long demandeId, CreatePropositionFournisseurRequest request) {
        DemandeUrgente demande = findDemandeForUpdate(demandeId);
        requireOpen(demande);

        PropositionFournisseur proposition = new PropositionFournisseur(demande, request.fournisseurUserId(),
                request.quantiteProposee(), request.prixUnitaire());
        return toResponse(propositionRepository.save(proposition));
    }

    @Transactional(readOnly = true)
    public List<PropositionFournisseurResponse> findAll(Long demandeId) {
        if (!demandeRepository.existsById(demandeId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Emergency request not found");
        }

        return propositionRepository.findAllByDemandeUrgente_IdOrderById(demandeId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PropositionFournisseurResponse> findBySupplier(Long supplierId) {
        return propositionRepository.findAllByFournisseurUserIdOrderById(supplierId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PropositionFournisseurResponse findById(Long demandeId, Long proposalId) {
        return toResponse(findProposition(demandeId, proposalId));
    }

    @Transactional
    public PropositionFournisseurResponse update(Long demandeId, Long proposalId,
            UpdatePropositionFournisseurRequest request) {
        PropositionFournisseur proposition = findPropositionForUpdate(demandeId, proposalId);
        proposition.updateDetails(request.quantiteProposee(), request.prixUnitaire());
        return toResponse(proposition);
    }

    @Transactional
    public void delete(Long demandeId, Long proposalId) {
        propositionRepository.delete(findPropositionForUpdate(demandeId, proposalId));
    }

    private PropositionFournisseur findPropositionForUpdate(Long demandeId, Long proposalId) {
        DemandeUrgente demande = findDemandeForUpdate(demandeId);
        PropositionFournisseur proposition = findProposition(demandeId, proposalId);
        requireOpen(demande);
        return proposition;
    }

    private DemandeUrgente findDemandeForUpdate(Long demandeId) {
        return demandeRepository.findByIdForUpdate(demandeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Emergency request not found"));
    }

    private PropositionFournisseur findProposition(Long demandeId, Long proposalId) {
        return propositionRepository.findByIdAndDemandeUrgente_Id(proposalId, demandeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Supplier proposal not found"));
    }

    private void requireOpen(DemandeUrgente demande) {
        if (demande.getStatut() != StatutDemandeUrgente.OUVERTE || demande.getPropositionRetenueId() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Supplier proposals can only be changed for an open emergency request");
        }
    }

    private PropositionFournisseurResponse toResponse(PropositionFournisseur proposition) {
        return new PropositionFournisseurResponse(
                proposition.getId(),
                proposition.getDemandeUrgente().getId(),
                proposition.getFournisseurUserId(),
                proposition.getQuantiteProposee(),
                proposition.getPrixUnitaire(),
                proposition.getStatut());
    }
}

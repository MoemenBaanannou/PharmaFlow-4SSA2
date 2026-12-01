package com.pharmaflow.pharmacyinventoryservice.service;

import com.pharmaflow.pharmacyinventoryservice.dto.MedicamentRequest;
import com.pharmaflow.pharmacyinventoryservice.dto.MedicamentResponse;
import com.pharmaflow.pharmacyinventoryservice.entity.Medicament;
import com.pharmaflow.pharmacyinventoryservice.exception.ConflictException;
import com.pharmaflow.pharmacyinventoryservice.exception.ResourceNotFoundException;
import com.pharmaflow.pharmacyinventoryservice.repository.MedicamentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class MedicamentService {

    private final MedicamentRepository medicamentRepository;

    @Transactional
    public MedicamentResponse create(MedicamentRequest request) {
        if (medicamentRepository.existsByCodeCIP(request.getCodeCIP())) {
            throw new ConflictException("Un médicament avec ce code CIP existe déjà");
        }
        Medicament m = Medicament.builder()
                .nom(request.getNom())
                .codeCIP(request.getCodeCIP())
                .description(request.getDescription())
                .forme(request.getForme())
                .dosage(request.getDosage())
                .prixReference(request.getPrixReference())
                .actif(request.getActif() != null ? request.getActif() : true)
                .build();
        return toResponse(medicamentRepository.save(m));
    }

    @Transactional(readOnly = true)
    public List<MedicamentResponse> findAll(String nom) {
        List<Medicament> list = (nom == null || nom.isBlank())
                ? medicamentRepository.findAll()
                : medicamentRepository.findByNomContainingIgnoreCase(nom);
        return list.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public MedicamentResponse findById(Long id) {
        return toResponse(getOrThrow(id));
    }

    @Transactional(readOnly = true)
    public boolean exists(Long id) {
        return medicamentRepository.existsById(id);
    }

    @Transactional
    public MedicamentResponse update(Long id, MedicamentRequest request) {
        Medicament m = getOrThrow(id);
        if (!m.getCodeCIP().equals(request.getCodeCIP())
                && medicamentRepository.existsByCodeCIP(request.getCodeCIP())) {
            throw new ConflictException("Un médicament avec ce code CIP existe déjà");
        }
        m.setNom(request.getNom());
        m.setCodeCIP(request.getCodeCIP());
        m.setDescription(request.getDescription());
        m.setForme(request.getForme());
        m.setDosage(request.getDosage());
        m.setPrixReference(request.getPrixReference());
        if (request.getActif() != null) {
            m.setActif(request.getActif());
        }
        return toResponse(medicamentRepository.save(m));
    }

    @Transactional
    public void delete(Long id) {
        medicamentRepository.delete(getOrThrow(id));
    }

    private Medicament getOrThrow(Long id) {
        return medicamentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Médicament introuvable : " + id));
    }

    private MedicamentResponse toResponse(Medicament m) {
        return MedicamentResponse.builder()
                .id(m.getId())
                .nom(m.getNom())
                .codeCIP(m.getCodeCIP())
                .description(m.getDescription())
                .forme(m.getForme())
                .dosage(m.getDosage())
                .prixReference(m.getPrixReference())
                .actif(m.getActif())
                .build();
    }
}

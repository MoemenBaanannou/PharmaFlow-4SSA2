package com.pharmaflow.pharmacyinventoryservice.service;

import com.pharmaflow.pharmacyinventoryservice.dto.LotStockRequest;
import com.pharmaflow.pharmacyinventoryservice.dto.LotStockResponse;
import com.pharmaflow.pharmacyinventoryservice.entity.LotStock;
import com.pharmaflow.pharmacyinventoryservice.entity.Medicament;
import com.pharmaflow.pharmacyinventoryservice.enums.StatutLot;
import com.pharmaflow.pharmacyinventoryservice.exception.ConflictException;
import com.pharmaflow.pharmacyinventoryservice.exception.ResourceNotFoundException;
import com.pharmaflow.pharmacyinventoryservice.repository.LotStockRepository;
import com.pharmaflow.pharmacyinventoryservice.repository.MedicamentRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LotStockService {

    private final LotStockRepository lotStockRepository;
    private final MedicamentRepository medicamentRepository;

    @Transactional
    public LotStockResponse create(LotStockRequest request) {
        Medicament medicament = medicamentRepository.findById(request.getMedicamentId())
                .orElseThrow(() -> new ResourceNotFoundException("Médicament introuvable : " + request.getMedicamentId()));

        if (lotStockRepository.existsByNumeroLotAndMedicamentIdAndPharmacieUserId(
                request.getNumeroLot(), request.getMedicamentId(), request.getPharmacieUserId())) {
            throw new ConflictException("Ce numéro de lot existe déjà pour ce médicament et cette pharmacie");
        }

        LotStock lot = LotStock.builder()
                .numeroLot(request.getNumeroLot())
                .quantiteDisponible(request.getQuantiteDisponible())
                .datePeremption(request.getDatePeremption())
                .dateReception(request.getDateReception() != null ? request.getDateReception() : LocalDate.now())
                .pharmacieUserId(request.getPharmacieUserId())
                .medicament(medicament)
                .build();
        lot.setStatut(calculerStatut(lot));
        return toResponse(lotStockRepository.save(lot));
    }

    @Transactional(readOnly = true)
    public List<LotStockResponse> findAll() {
        return lotStockRepository.findAll().stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<LotStockResponse> findByMedicament(Long medicamentId) {
        if (!medicamentRepository.existsById(medicamentId)) {
            throw new ResourceNotFoundException("Médicament introuvable : " + medicamentId);
        }
        return lotStockRepository.findByMedicamentId(medicamentId).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<LotStockResponse> findProchesPeremption(int jours) {
        LocalDate limite = LocalDate.now().plusDays(jours);
        return lotStockRepository.findByDatePeremptionBefore(limite).stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public LotStockResponse findById(Long id) {
        return toResponse(getOrThrow(id));
    }

    @Transactional
    public LotStockResponse update(Long id, LotStockRequest request) {
        LotStock lot = getOrThrow(id);
        Medicament medicament = medicamentRepository.findById(request.getMedicamentId())
                .orElseThrow(() -> new ResourceNotFoundException("Médicament introuvable : " + request.getMedicamentId()));

        lot.setNumeroLot(request.getNumeroLot());
        lot.setQuantiteDisponible(request.getQuantiteDisponible());
        lot.setDatePeremption(request.getDatePeremption());
        if (request.getDateReception() != null) {
            lot.setDateReception(request.getDateReception());
        }
        lot.setPharmacieUserId(request.getPharmacieUserId());
        lot.setMedicament(medicament);
        lot.setStatut(calculerStatut(lot));
        return toResponse(lotStockRepository.save(lot));
    }

    @Transactional
    public void delete(Long id) {
        lotStockRepository.delete(getOrThrow(id));
    }

    // Appelé par le service Claims
    @Transactional
    public LotStockResponse bloquer(Long id, int quantite) {
        LotStock lot = getOrThrow(id);
        if (lot.getQuantiteDisponible() < quantite) {
            throw new ConflictException("Stock insuffisant : disponible = " + lot.getQuantiteDisponible());
        }
        lot.setQuantiteDisponible(lot.getQuantiteDisponible() - quantite);
        lot.setQuantiteBloquee(lot.getQuantiteBloquee() + quantite);
        lot.setStatut(calculerStatut(lot));
        return toResponse(lotStockRepository.save(lot));
    }

    private StatutLot calculerStatut(LotStock lot) {
        if (lot.getDatePeremption().isBefore(LocalDate.now())) {
            return StatutLot.PERIME;
        }
        if (lot.getQuantiteDisponible() == 0) {
            return lot.getQuantiteBloquee() > 0 ? StatutLot.BLOQUE : StatutLot.EPUISE;
        }
        return StatutLot.DISPONIBLE;
    }

    private LotStock getOrThrow(Long id) {
        return lotStockRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Lot introuvable : " + id));
    }

    private LotStockResponse toResponse(LotStock l) {
        return LotStockResponse.builder()
                .id(l.getId())
                .numeroLot(l.getNumeroLot())
                .quantiteDisponible(l.getQuantiteDisponible())
                .quantiteBloquee(l.getQuantiteBloquee())
                .datePeremption(l.getDatePeremption())
                .dateReception(l.getDateReception())
                .statut(l.getStatut())
                .pharmacieUserId(l.getPharmacieUserId())
                .medicamentId(l.getMedicament().getId())
                .medicamentNom(l.getMedicament().getNom())
                .build();
    }
}

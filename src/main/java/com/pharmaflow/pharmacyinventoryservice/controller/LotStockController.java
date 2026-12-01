package com.pharmaflow.pharmacyinventoryservice.controller;

import com.pharmaflow.pharmacyinventoryservice.dto.BlocageRequest;
import com.pharmaflow.pharmacyinventoryservice.dto.LotStockRequest;
import com.pharmaflow.pharmacyinventoryservice.dto.LotStockResponse;
import com.pharmaflow.pharmacyinventoryservice.service.LotStockService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class LotStockController {

    private final LotStockService lotStockService;

    @PostMapping("/lots")
    public ResponseEntity<LotStockResponse> create(@Valid @RequestBody LotStockRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(lotStockService.create(request));
    }

    @GetMapping("/lots")
    public List<LotStockResponse> findAll() {
        return lotStockService.findAll();
    }

    @GetMapping("/lots/{id}")
    public LotStockResponse findById(@PathVariable Long id) {
        return lotStockService.findById(id);
    }

    @GetMapping("/medicaments/{medicamentId}/lots")
    public List<LotStockResponse> findByMedicament(@PathVariable Long medicamentId) {
        return lotStockService.findByMedicament(medicamentId);
    }

    @GetMapping("/lots/peremption")
    public List<LotStockResponse> prochesPeremption(@RequestParam(defaultValue = "30") int jours) {
        return lotStockService.findProchesPeremption(jours);
    }

    @PutMapping("/lots/{id}")
    public LotStockResponse update(@PathVariable Long id, @Valid @RequestBody LotStockRequest request) {
        return lotStockService.update(id, request);
    }

    @DeleteMapping("/lots/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        lotStockService.delete(id);
        return ResponseEntity.noContent().build();
    }

    // Endpoint utilisé par Claims pour bloquer une quantité d'un lot
    @PostMapping("/lots/{id}/bloquer")
    public LotStockResponse bloquer(@PathVariable Long id, @Valid @RequestBody BlocageRequest request) {
        return lotStockService.bloquer(id, request.getQuantite());
    }
}

package com.pharmaflow.pharmacyinventoryservice.controller;

import com.pharmaflow.pharmacyinventoryservice.dto.MedicamentRequest;
import com.pharmaflow.pharmacyinventoryservice.dto.MedicamentResponse;
import com.pharmaflow.pharmacyinventoryservice.service.MedicamentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/medicaments")
@RequiredArgsConstructor
public class MedicamentController {

    private final MedicamentService medicamentService;

    @PostMapping
    public ResponseEntity<MedicamentResponse> create(@Valid @RequestBody MedicamentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(medicamentService.create(request));
    }

    @GetMapping
    public List<MedicamentResponse> findAll(@RequestParam(required = false) String nom) {
        return medicamentService.findAll(nom);
    }

    @GetMapping("/{id}")
    public MedicamentResponse findById(@PathVariable Long id) {
        return medicamentService.findById(id);
    }

    // Endpoint utilisé par Supplier pour vérifier l'existence d'un médicament
    @GetMapping("/{id}/exists")
    public ResponseEntity<Boolean> exists(@PathVariable Long id) {
        return ResponseEntity.ok(medicamentService.exists(id));
    }

    @PutMapping("/{id}")
    public MedicamentResponse update(@PathVariable Long id, @Valid @RequestBody MedicamentRequest request) {
        return medicamentService.update(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        medicamentService.delete(id);
        return ResponseEntity.noContent().build();
    }
}

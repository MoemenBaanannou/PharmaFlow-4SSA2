package tn.esprit.pharmflow.campaignservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.pharmflow.campaignservice.dto.RegistrationRequest;
import tn.esprit.pharmflow.campaignservice.dto.RegistrationResponse;
import tn.esprit.pharmflow.campaignservice.service.RegistrationService;

import java.util.List;

@RestController
@RequestMapping("/api/campaigns/registrations")
@CrossOrigin(origins = "*")
@RequiredArgsConstructor
public class RegistrationController {

    private final RegistrationService registrationService;

    @PostMapping
    public ResponseEntity<RegistrationResponse> register(@Valid @RequestBody RegistrationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(registrationService.register(request));
    }

    @GetMapping("/event/{eventId}")
    public ResponseEntity<List<RegistrationResponse>> getByEvent(@PathVariable String eventId) {
        return ResponseEntity.ok(registrationService.getRegistrationsByEvent(eventId));
    }

    @GetMapping("/participant/{participantId}")
    public ResponseEntity<List<RegistrationResponse>> getByParticipant(@PathVariable String participantId) {
        return ResponseEntity.ok(registrationService.getRegistrationsByParticipant(participantId));
    }

    @PutMapping("/{id}/confirm")
    public ResponseEntity<RegistrationResponse> confirm(@PathVariable String id) {
        return ResponseEntity.ok(registrationService.confirmRegistration(id));
    }

    @PutMapping("/{id}/cancel")
    public ResponseEntity<RegistrationResponse> cancel(@PathVariable String id) {
        return ResponseEntity.ok(registrationService.cancelRegistration(id));
    }

    @PutMapping("/{id}/attend")
    public ResponseEntity<RegistrationResponse> markAttended(@PathVariable String id) {
        return ResponseEntity.ok(registrationService.markAttended(id));
    }
}

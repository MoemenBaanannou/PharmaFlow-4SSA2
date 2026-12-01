package tn.esprit.pharmflow.campaignservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.pharmflow.campaignservice.dto.EvaluationRequest;
import tn.esprit.pharmflow.campaignservice.dto.EvaluationResponse;
import tn.esprit.pharmflow.campaignservice.service.EvaluationService;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/campaigns/evaluations")
@CrossOrigin(origins = "*")
@RequiredArgsConstructor
public class EvaluationController {

    private final EvaluationService evaluationService;

    @PostMapping
    public ResponseEntity<EvaluationResponse> submitEvaluation(@Valid @RequestBody EvaluationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(evaluationService.submitEvaluation(request));
    }

    @GetMapping("/event/{eventId}")
    public ResponseEntity<List<EvaluationResponse>> getByEvent(@PathVariable String eventId) {
        return ResponseEntity.ok(evaluationService.getEvaluationsByEvent(eventId));
    }

    @GetMapping("/event/{eventId}/average")
    public ResponseEntity<Map<String, Double>> getAverageRating(@PathVariable String eventId) {
        return ResponseEntity.ok(Map.of("averageRating", evaluationService.getAverageRating(eventId)));
    }
}

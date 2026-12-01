package tn.esprit.pharmflow.campaignservice.service;

import tn.esprit.pharmflow.campaignservice.dto.EvaluationRequest;
import tn.esprit.pharmflow.campaignservice.dto.EvaluationResponse;

import java.util.List;

public interface EvaluationService {
    EvaluationResponse submitEvaluation(EvaluationRequest request);
    List<EvaluationResponse> getEvaluationsByEvent(String eventId);
    double getAverageRating(String eventId);
}

package tn.esprit.pharmflow.campaignservice.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tn.esprit.pharmflow.campaignservice.dto.EvaluationRequest;
import tn.esprit.pharmflow.campaignservice.dto.EvaluationResponse;
import tn.esprit.pharmflow.campaignservice.entity.Evaluation;
import tn.esprit.pharmflow.campaignservice.exception.ResourceNotFoundException;
import tn.esprit.pharmflow.campaignservice.repository.CampaignEventRepository;
import tn.esprit.pharmflow.campaignservice.repository.EvaluationRepository;
import tn.esprit.pharmflow.campaignservice.service.EvaluationService;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class EvaluationServiceImpl implements EvaluationService {

    private final EvaluationRepository evaluationRepository;
    private final CampaignEventRepository eventRepository;

    @Override
    public EvaluationResponse submitEvaluation(EvaluationRequest request) {
        if (!eventRepository.existsById(request.getEventId())) {
            throw new ResourceNotFoundException("Événement introuvable : " + request.getEventId());
        }
        Evaluation evaluation = Evaluation.builder()
                .eventId(request.getEventId())
                .participantId(request.getParticipantId())
                .rating(request.getRating())
                .comment(request.getComment())
                .submittedAt(LocalDateTime.now())
                .build();
        return toResponse(evaluationRepository.save(evaluation));
    }

    @Override
    public List<EvaluationResponse> getEvaluationsByEvent(String eventId) {
        return evaluationRepository.findByEventId(eventId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public double getAverageRating(String eventId) {
        List<Evaluation> evaluations = evaluationRepository.findByEventId(eventId);
        if (evaluations.isEmpty()) {
            return 0.0;
        }
        double avg = evaluations.stream()
                .mapToInt(Evaluation::getRating)
                .average()
                .orElse(0.0);
        return Math.round(avg * 100.0) / 100.0;
    }

    private EvaluationResponse toResponse(Evaluation evaluation) {
        return EvaluationResponse.builder()
                .id(evaluation.getId())
                .eventId(evaluation.getEventId())
                .participantId(evaluation.getParticipantId())
                .rating(evaluation.getRating())
                .comment(evaluation.getComment())
                .submittedAt(evaluation.getSubmittedAt())
                .build();
    }
}

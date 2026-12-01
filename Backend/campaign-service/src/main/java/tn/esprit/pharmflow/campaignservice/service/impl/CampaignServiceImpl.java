package tn.esprit.pharmflow.campaignservice.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tn.esprit.pharmflow.campaignservice.dto.CampaignRequest;
import tn.esprit.pharmflow.campaignservice.dto.CampaignResponse;
import tn.esprit.pharmflow.campaignservice.dto.CampaignStatsResponse;
import tn.esprit.pharmflow.campaignservice.entity.Campaign;
import tn.esprit.pharmflow.campaignservice.entity.CampaignEvent;
import tn.esprit.pharmflow.campaignservice.entity.Evaluation;
import tn.esprit.pharmflow.campaignservice.enums.CampaignStatus;
import tn.esprit.pharmflow.campaignservice.enums.EventStatus;
import tn.esprit.pharmflow.campaignservice.exception.BadRequestException;
import tn.esprit.pharmflow.campaignservice.exception.ResourceNotFoundException;
import tn.esprit.pharmflow.campaignservice.messaging.CampaignEventPublisher;
import tn.esprit.pharmflow.campaignservice.repository.CampaignEventRepository;
import tn.esprit.pharmflow.campaignservice.repository.CampaignRepository;
import tn.esprit.pharmflow.campaignservice.repository.EvaluationRepository;
import tn.esprit.pharmflow.campaignservice.repository.RegistrationRepository;
import tn.esprit.pharmflow.campaignservice.service.CampaignService;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CampaignServiceImpl implements CampaignService {

    private final CampaignRepository campaignRepository;
    private final CampaignEventRepository eventRepository;
    private final RegistrationRepository registrationRepository;
    private final EvaluationRepository evaluationRepository;
    private final CampaignEventPublisher eventPublisher;

    @Override
    public CampaignResponse createCampaign(CampaignRequest request) {
        if (request.getEndDate().isBefore(request.getStartDate())) {
            throw new BadRequestException("La date de fin doit être postérieure à la date de début");
        }
        LocalDateTime now = LocalDateTime.now();
        Campaign campaign = Campaign.builder()
                .title(request.getTitle())
                .description(request.getDescription())
                .objective(request.getObjective())
                .startDate(request.getStartDate())
                .endDate(request.getEndDate())
                .status(CampaignStatus.DRAFT)
                .targetAudience(request.getTargetAudience())
                .createdBy(request.getCreatedBy())
                .createdAt(now)
                .updatedAt(now)
                .build();
        Campaign saved = campaignRepository.save(campaign);
        eventPublisher.publishCampaignCreated(saved.getId(), saved.getTitle());
        return toResponse(saved);
    }

    @Override
    public List<CampaignResponse> getAllCampaigns() {
        return campaignRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public CampaignResponse getCampaignById(String id) {
        return toResponse(findById(id));
    }

    @Override
    public CampaignResponse updateCampaign(String id, CampaignRequest request) {
        if (request.getEndDate().isBefore(request.getStartDate())) {
            throw new BadRequestException("La date de fin doit être postérieure à la date de début");
        }
        Campaign campaign = findById(id);
        campaign.setTitle(request.getTitle());
        campaign.setDescription(request.getDescription());
        campaign.setObjective(request.getObjective());
        campaign.setStartDate(request.getStartDate());
        campaign.setEndDate(request.getEndDate());
        campaign.setTargetAudience(request.getTargetAudience());
        if (request.getCreatedBy() != null) {
            campaign.setCreatedBy(request.getCreatedBy());
        }
        campaign.setUpdatedAt(LocalDateTime.now());
        Campaign updated = campaignRepository.save(campaign);
        eventPublisher.publishCampaignUpdated(updated.getId(), updated.getStatus().name());
        return toResponse(updated);
    }

    @Override
    public void deleteCampaign(String id) {
        Campaign campaign = findById(id);
        campaignRepository.delete(campaign);
    }

    @Override
    public CampaignResponse activateCampaign(String id) {
        Campaign campaign = findById(id);
        if (campaign.getStatus() == CampaignStatus.CANCELLED || campaign.getStatus() == CampaignStatus.COMPLETED) {
            throw new BadRequestException("Impossible d'activer une campagne terminée ou annulée");
        }
        campaign.setStatus(CampaignStatus.ACTIVE);
        campaign.setUpdatedAt(LocalDateTime.now());
        Campaign saved = campaignRepository.save(campaign);
        eventPublisher.publishCampaignUpdated(saved.getId(), saved.getStatus().name());
        return toResponse(saved);
    }

    @Override
    public CampaignResponse completeCampaign(String id) {
        Campaign campaign = findById(id);
        if (campaign.getStatus() == CampaignStatus.CANCELLED) {
            throw new BadRequestException("Impossible de terminer une campagne annulée");
        }
        campaign.setStatus(CampaignStatus.COMPLETED);
        campaign.setUpdatedAt(LocalDateTime.now());
        Campaign saved = campaignRepository.save(campaign);
        eventPublisher.publishCampaignUpdated(saved.getId(), saved.getStatus().name());
        return toResponse(saved);
    }

    @Override
    public CampaignResponse cancelCampaign(String id) {
        Campaign campaign = findById(id);
        if (campaign.getStatus() == CampaignStatus.COMPLETED) {
            throw new BadRequestException("Impossible d'annuler une campagne déjà terminée");
        }
        campaign.setStatus(CampaignStatus.CANCELLED);
        campaign.setUpdatedAt(LocalDateTime.now());
        Campaign saved = campaignRepository.save(campaign);
        eventPublisher.publishCampaignUpdated(saved.getId(), saved.getStatus().name());
        return toResponse(saved);
    }

    @Override
    public CampaignStatsResponse getCampaignStats(String id) {
        findById(id);
        List<CampaignEvent> events = eventRepository.findByCampaignId(id);
        long totalEvents = events.size();
        long totalRegistrations = 0;
        double ratingSum = 0;
        long ratingCount = 0;
        long completedEvents = 0;

        for (CampaignEvent event : events) {
            totalRegistrations += registrationRepository.findByEventId(event.getId()).size();
            List<Evaluation> evals = evaluationRepository.findByEventId(event.getId());
            for (Evaluation eval : evals) {
                ratingSum += eval.getRating();
                ratingCount++;
            }
            if (event.getStatus() == EventStatus.COMPLETED) {
                completedEvents++;
            }
        }

        double averageRating = ratingCount > 0 ? Math.round((ratingSum / ratingCount) * 100.0) / 100.0 : 0.0;
        double completionRate = totalEvents > 0 ? Math.round(((double) completedEvents / totalEvents) * 10000.0) / 100.0 : 0.0;

        return CampaignStatsResponse.builder()
                .totalEvents(totalEvents)
                .totalRegistrations(totalRegistrations)
                .averageRating(averageRating)
                .completionRate(completionRate)
                .build();
    }

    @Override
    public List<CampaignResponse> getCampaignsByStatus(CampaignStatus status) {
        return campaignRepository.findByStatus(status).stream()
                .map(this::toResponse)
                .toList();
    }

    private Campaign findById(String id) {
        return campaignRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Campagne introuvable : " + id));
    }

    private CampaignResponse toResponse(Campaign campaign) {
        return CampaignResponse.builder()
                .id(campaign.getId())
                .title(campaign.getTitle())
                .description(campaign.getDescription())
                .objective(campaign.getObjective())
                .startDate(campaign.getStartDate())
                .endDate(campaign.getEndDate())
                .status(campaign.getStatus())
                .targetAudience(campaign.getTargetAudience())
                .createdBy(campaign.getCreatedBy())
                .createdAt(campaign.getCreatedAt())
                .updatedAt(campaign.getUpdatedAt())
                .build();
    }
}

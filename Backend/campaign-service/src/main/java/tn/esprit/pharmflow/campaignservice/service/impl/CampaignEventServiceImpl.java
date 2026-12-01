package tn.esprit.pharmflow.campaignservice.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tn.esprit.pharmflow.campaignservice.dto.EventRequest;
import tn.esprit.pharmflow.campaignservice.dto.EventResponse;
import tn.esprit.pharmflow.campaignservice.entity.CampaignEvent;
import tn.esprit.pharmflow.campaignservice.enums.EventStatus;
import tn.esprit.pharmflow.campaignservice.exception.BadRequestException;
import tn.esprit.pharmflow.campaignservice.exception.ResourceNotFoundException;
import tn.esprit.pharmflow.campaignservice.messaging.CampaignEventPublisher;
import tn.esprit.pharmflow.campaignservice.repository.CampaignEventRepository;
import tn.esprit.pharmflow.campaignservice.repository.CampaignRepository;
import tn.esprit.pharmflow.campaignservice.service.CampaignEventService;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CampaignEventServiceImpl implements CampaignEventService {

    private final CampaignEventRepository eventRepository;
    private final CampaignRepository campaignRepository;
    private final CampaignEventPublisher eventPublisher;

    @Override
    public EventResponse createEvent(EventRequest request) {
        if (!campaignRepository.existsById(request.getCampaignId())) {
            throw new ResourceNotFoundException("Campagne introuvable : " + request.getCampaignId());
        }
        if (request.getEndTime().isBefore(request.getStartTime())) {
            throw new BadRequestException("L'heure de fin doit être postérieure à l'heure de début");
        }
        CampaignEvent event = CampaignEvent.builder()
                .campaignId(request.getCampaignId())
                .title(request.getTitle())
                .description(request.getDescription())
                .eventDate(request.getEventDate())
                .startTime(request.getStartTime())
                .endTime(request.getEndTime())
                .location(request.getLocation())
                .maxParticipants(request.getMaxParticipants())
                .currentParticipants(0)
                .status(EventStatus.SCHEDULED)
                .build();
        CampaignEvent saved = eventRepository.save(event);
        eventPublisher.publishEventCreated(saved.getId(), saved.getCampaignId(), saved.getTitle());
        return toResponse(saved);
    }

    @Override
    public EventResponse getEventById(String id) {
        return toResponse(findById(id));
    }

    @Override
    public EventResponse updateEvent(String id, EventRequest request) {
        if (request.getEndTime().isBefore(request.getStartTime())) {
            throw new BadRequestException("L'heure de fin doit être postérieure à l'heure de début");
        }
        CampaignEvent event = findById(id);
        if (request.getMaxParticipants() < event.getCurrentParticipants()) {
            throw new BadRequestException("La capacité maximale ne peut pas être inférieure au nombre d'inscrits actuel");
        }
        event.setTitle(request.getTitle());
        event.setDescription(request.getDescription());
        event.setEventDate(request.getEventDate());
        event.setStartTime(request.getStartTime());
        event.setEndTime(request.getEndTime());
        event.setLocation(request.getLocation());
        event.setMaxParticipants(request.getMaxParticipants());
        return toResponse(eventRepository.save(event));
    }

    @Override
    public void deleteEvent(String id) {
        CampaignEvent event = findById(id);
        eventRepository.delete(event);
    }

    @Override
    public List<EventResponse> getEventsByCampaign(String campaignId) {
        return eventRepository.findByCampaignId(campaignId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public EventResponse cancelEvent(String id) {
        CampaignEvent event = findById(id);
        if (event.getStatus() == EventStatus.COMPLETED) {
            throw new BadRequestException("Impossible d'annuler un événement déjà terminé");
        }
        event.setStatus(EventStatus.CANCELLED);
        return toResponse(eventRepository.save(event));
    }

    private CampaignEvent findById(String id) {
        return eventRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Événement introuvable : " + id));
    }

    private EventResponse toResponse(CampaignEvent event) {
        return EventResponse.builder()
                .id(event.getId())
                .campaignId(event.getCampaignId())
                .title(event.getTitle())
                .description(event.getDescription())
                .eventDate(event.getEventDate())
                .startTime(event.getStartTime())
                .endTime(event.getEndTime())
                .location(event.getLocation())
                .maxParticipants(event.getMaxParticipants())
                .currentParticipants(event.getCurrentParticipants())
                .status(event.getStatus())
                .build();
    }
}

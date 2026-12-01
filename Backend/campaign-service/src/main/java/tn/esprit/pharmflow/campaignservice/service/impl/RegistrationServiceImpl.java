package tn.esprit.pharmflow.campaignservice.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tn.esprit.pharmflow.campaignservice.dto.RegistrationRequest;
import tn.esprit.pharmflow.campaignservice.dto.RegistrationResponse;
import tn.esprit.pharmflow.campaignservice.entity.CampaignEvent;
import tn.esprit.pharmflow.campaignservice.entity.Registration;
import tn.esprit.pharmflow.campaignservice.enums.EventStatus;
import tn.esprit.pharmflow.campaignservice.enums.RegistrationStatus;
import tn.esprit.pharmflow.campaignservice.exception.BadRequestException;
import tn.esprit.pharmflow.campaignservice.exception.ResourceNotFoundException;
import tn.esprit.pharmflow.campaignservice.messaging.CampaignEventPublisher;
import tn.esprit.pharmflow.campaignservice.repository.CampaignEventRepository;
import tn.esprit.pharmflow.campaignservice.repository.RegistrationRepository;
import tn.esprit.pharmflow.campaignservice.service.RegistrationService;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RegistrationServiceImpl implements RegistrationService {

    private final RegistrationRepository registrationRepository;
    private final CampaignEventRepository eventRepository;
    private final CampaignEventPublisher eventPublisher;

    @Override
    public RegistrationResponse register(RegistrationRequest request) {
        CampaignEvent event = eventRepository.findById(request.getEventId())
                .orElseThrow(() -> new ResourceNotFoundException("Événement introuvable : " + request.getEventId()));

        if (event.getStatus() == EventStatus.CANCELLED || event.getStatus() == EventStatus.COMPLETED) {
            throw new BadRequestException("Les inscriptions sont fermées pour cet événement");
        }
        if (event.getCurrentParticipants() >= event.getMaxParticipants()) {
            throw new BadRequestException("L'événement a atteint sa capacité maximale");
        }
        if (registrationRepository.existsByEventIdAndParticipantId(request.getEventId(), request.getParticipantId())) {
            throw new BadRequestException("Le participant est déjà inscrit à cet événement");
        }

        Registration registration = Registration.builder()
                .eventId(request.getEventId())
                .participantId(request.getParticipantId())
                .registrationDate(LocalDateTime.now())
                .status(RegistrationStatus.PENDING)
                .build();

        event.setCurrentParticipants(event.getCurrentParticipants() + 1);
        eventRepository.save(event);

        return toResponse(registrationRepository.save(registration));
    }

    @Override
    public List<RegistrationResponse> getRegistrationsByEvent(String eventId) {
        return registrationRepository.findByEventId(eventId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public List<RegistrationResponse> getRegistrationsByParticipant(String participantId) {
        return registrationRepository.findByParticipantId(participantId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public RegistrationResponse confirmRegistration(String id) {
        Registration registration = findById(id);
        if (registration.getStatus() == RegistrationStatus.CANCELLED) {
            throw new BadRequestException("Impossible de confirmer une inscription annulée");
        }
        registration.setStatus(RegistrationStatus.CONFIRMED);
        Registration saved = registrationRepository.save(registration);
        eventPublisher.publishRegistrationConfirmed(saved.getId(), saved.getEventId(), saved.getParticipantId());
        return toResponse(saved);
    }

    @Override
    public RegistrationResponse cancelRegistration(String id) {
        Registration registration = findById(id);
        if (registration.getStatus() == RegistrationStatus.CANCELLED) {
            throw new BadRequestException("L'inscription est déjà annulée");
        }
        registration.setStatus(RegistrationStatus.CANCELLED);
        Registration saved = registrationRepository.save(registration);

        eventRepository.findById(registration.getEventId()).ifPresent(event -> {
            if (event.getCurrentParticipants() > 0) {
                event.setCurrentParticipants(event.getCurrentParticipants() - 1);
                eventRepository.save(event);
            }
        });

        return toResponse(saved);
    }

    @Override
    public RegistrationResponse markAttended(String id) {
        Registration registration = findById(id);
        if (registration.getStatus() == RegistrationStatus.CANCELLED) {
            throw new BadRequestException("Impossible de marquer présente une inscription annulée");
        }
        registration.setStatus(RegistrationStatus.ATTENDED);
        registration.setAttendedAt(LocalDateTime.now());
        return toResponse(registrationRepository.save(registration));
    }

    private Registration findById(String id) {
        return registrationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Inscription introuvable : " + id));
    }

    private RegistrationResponse toResponse(Registration registration) {
        return RegistrationResponse.builder()
                .id(registration.getId())
                .eventId(registration.getEventId())
                .participantId(registration.getParticipantId())
                .registrationDate(registration.getRegistrationDate())
                .status(registration.getStatus())
                .attendedAt(registration.getAttendedAt())
                .build();
    }
}

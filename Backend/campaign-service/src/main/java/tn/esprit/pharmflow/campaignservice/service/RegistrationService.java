package tn.esprit.pharmflow.campaignservice.service;

import tn.esprit.pharmflow.campaignservice.dto.RegistrationRequest;
import tn.esprit.pharmflow.campaignservice.dto.RegistrationResponse;

import java.util.List;

public interface RegistrationService {
    RegistrationResponse register(RegistrationRequest request);
    List<RegistrationResponse> getRegistrationsByEvent(String eventId);
    List<RegistrationResponse> getRegistrationsByParticipant(String participantId);
    RegistrationResponse confirmRegistration(String id);
    RegistrationResponse cancelRegistration(String id);
    RegistrationResponse markAttended(String id);
}

package tn.esprit.pharmflow.campaignservice.service;

import tn.esprit.pharmflow.campaignservice.dto.EventRequest;
import tn.esprit.pharmflow.campaignservice.dto.EventResponse;

import java.util.List;

public interface CampaignEventService {
    EventResponse createEvent(EventRequest request);
    EventResponse getEventById(String id);
    EventResponse updateEvent(String id, EventRequest request);
    void deleteEvent(String id);
    List<EventResponse> getEventsByCampaign(String campaignId);
    EventResponse cancelEvent(String id);
}

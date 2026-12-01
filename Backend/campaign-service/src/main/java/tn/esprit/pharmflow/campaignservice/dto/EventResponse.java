package tn.esprit.pharmflow.campaignservice.dto;

import lombok.Builder;
import lombok.Data;
import tn.esprit.pharmflow.campaignservice.enums.EventStatus;

import java.time.LocalDate;
import java.time.LocalTime;

@Data
@Builder
public class EventResponse {
    private String id;
    private String campaignId;
    private String title;
    private String description;
    private LocalDate eventDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private String location;
    private int maxParticipants;
    private int currentParticipants;
    private EventStatus status;
}

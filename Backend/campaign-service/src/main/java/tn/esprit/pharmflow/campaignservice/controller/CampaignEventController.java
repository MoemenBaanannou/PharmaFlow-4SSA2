package tn.esprit.pharmflow.campaignservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.pharmflow.campaignservice.dto.EventRequest;
import tn.esprit.pharmflow.campaignservice.dto.EventResponse;
import tn.esprit.pharmflow.campaignservice.service.CampaignEventService;

import java.util.List;

@RestController
@RequestMapping("/api/campaigns/events")
@CrossOrigin(origins = "*")
@RequiredArgsConstructor
public class CampaignEventController {

    private final CampaignEventService eventService;

    @PostMapping
    public ResponseEntity<EventResponse> createEvent(@Valid @RequestBody EventRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(eventService.createEvent(request));
    }

    @GetMapping("/{id}")
    public ResponseEntity<EventResponse> getEventById(@PathVariable String id) {
        return ResponseEntity.ok(eventService.getEventById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<EventResponse> updateEvent(@PathVariable String id, @Valid @RequestBody EventRequest request) {
        return ResponseEntity.ok(eventService.updateEvent(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteEvent(@PathVariable String id) {
        eventService.deleteEvent(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/campaign/{campaignId}")
    public ResponseEntity<List<EventResponse>> getEventsByCampaign(@PathVariable String campaignId) {
        return ResponseEntity.ok(eventService.getEventsByCampaign(campaignId));
    }

    @PutMapping("/{id}/cancel")
    public ResponseEntity<EventResponse> cancelEvent(@PathVariable String id) {
        return ResponseEntity.ok(eventService.cancelEvent(id));
    }
}

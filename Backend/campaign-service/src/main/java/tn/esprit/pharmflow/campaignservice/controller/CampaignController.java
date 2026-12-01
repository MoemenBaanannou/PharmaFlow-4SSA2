package tn.esprit.pharmflow.campaignservice.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.pharmflow.campaignservice.dto.CampaignRequest;
import tn.esprit.pharmflow.campaignservice.dto.CampaignResponse;
import tn.esprit.pharmflow.campaignservice.dto.CampaignStatsResponse;
import tn.esprit.pharmflow.campaignservice.enums.CampaignStatus;
import tn.esprit.pharmflow.campaignservice.service.CampaignService;

import java.util.List;

@RestController
@RequestMapping("/api/campaigns")
@CrossOrigin(origins = "*")
@RequiredArgsConstructor
public class CampaignController {

    private final CampaignService campaignService;

    @PostMapping
    public ResponseEntity<CampaignResponse> createCampaign(@Valid @RequestBody CampaignRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(campaignService.createCampaign(request));
    }

    @GetMapping
    public ResponseEntity<List<CampaignResponse>> getAllCampaigns() {
        return ResponseEntity.ok(campaignService.getAllCampaigns());
    }

    @GetMapping("/{id}")
    public ResponseEntity<CampaignResponse> getCampaignById(@PathVariable String id) {
        return ResponseEntity.ok(campaignService.getCampaignById(id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<CampaignResponse> updateCampaign(@PathVariable String id, @Valid @RequestBody CampaignRequest request) {
        return ResponseEntity.ok(campaignService.updateCampaign(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCampaign(@PathVariable String id) {
        campaignService.deleteCampaign(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/activate")
    public ResponseEntity<CampaignResponse> activateCampaign(@PathVariable String id) {
        return ResponseEntity.ok(campaignService.activateCampaign(id));
    }

    @PutMapping("/{id}/complete")
    public ResponseEntity<CampaignResponse> completeCampaign(@PathVariable String id) {
        return ResponseEntity.ok(campaignService.completeCampaign(id));
    }

    @PutMapping("/{id}/cancel")
    public ResponseEntity<CampaignResponse> cancelCampaign(@PathVariable String id) {
        return ResponseEntity.ok(campaignService.cancelCampaign(id));
    }

    @GetMapping("/{id}/stats")
    public ResponseEntity<CampaignStatsResponse> getCampaignStats(@PathVariable String id) {
        return ResponseEntity.ok(campaignService.getCampaignStats(id));
    }

    @GetMapping("/status/{status}")
    public ResponseEntity<List<CampaignResponse>> getCampaignsByStatus(@PathVariable CampaignStatus status) {
        return ResponseEntity.ok(campaignService.getCampaignsByStatus(status));
    }
}

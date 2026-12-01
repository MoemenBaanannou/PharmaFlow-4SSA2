package tn.esprit.pharmflow.campaignservice.service;

import tn.esprit.pharmflow.campaignservice.dto.CampaignRequest;
import tn.esprit.pharmflow.campaignservice.dto.CampaignResponse;
import tn.esprit.pharmflow.campaignservice.dto.CampaignStatsResponse;
import tn.esprit.pharmflow.campaignservice.enums.CampaignStatus;

import java.util.List;

public interface CampaignService {
    CampaignResponse createCampaign(CampaignRequest request);
    List<CampaignResponse> getAllCampaigns();
    CampaignResponse getCampaignById(String id);
    CampaignResponse updateCampaign(String id, CampaignRequest request);
    void deleteCampaign(String id);
    CampaignResponse activateCampaign(String id);
    CampaignResponse completeCampaign(String id);
    CampaignResponse cancelCampaign(String id);
    CampaignStatsResponse getCampaignStats(String id);
    List<CampaignResponse> getCampaignsByStatus(CampaignStatus status);
}

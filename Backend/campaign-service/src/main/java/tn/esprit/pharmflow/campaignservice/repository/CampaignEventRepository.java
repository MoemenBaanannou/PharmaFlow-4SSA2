package tn.esprit.pharmflow.campaignservice.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;
import tn.esprit.pharmflow.campaignservice.entity.CampaignEvent;

import java.util.List;

@Repository
public interface CampaignEventRepository extends MongoRepository<CampaignEvent, String> {
    List<CampaignEvent> findByCampaignId(String campaignId);
}

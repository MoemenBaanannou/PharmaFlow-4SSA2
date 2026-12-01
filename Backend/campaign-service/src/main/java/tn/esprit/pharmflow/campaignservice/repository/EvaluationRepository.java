package tn.esprit.pharmflow.campaignservice.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;
import tn.esprit.pharmflow.campaignservice.entity.Evaluation;

import java.util.List;

@Repository
public interface EvaluationRepository extends MongoRepository<Evaluation, String> {
    List<Evaluation> findByEventId(String eventId);
    List<Evaluation> findByParticipantId(String participantId);
}

package tn.esprit.pharmflow.campaignservice.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;
import tn.esprit.pharmflow.campaignservice.entity.Registration;

import java.util.List;
import java.util.Optional;

@Repository
public interface RegistrationRepository extends MongoRepository<Registration, String> {
    List<Registration> findByEventId(String eventId);
    List<Registration> findByParticipantId(String participantId);
    Optional<Registration> findByEventIdAndParticipantId(String eventId, String participantId);
    boolean existsByEventIdAndParticipantId(String eventId, String participantId);
}

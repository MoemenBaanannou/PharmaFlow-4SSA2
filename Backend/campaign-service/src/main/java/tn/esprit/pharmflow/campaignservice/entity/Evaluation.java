package tn.esprit.pharmflow.campaignservice.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "evaluations")
public class Evaluation {
    @Id
    private String id;
    private String eventId;
    private String participantId;
    private int rating;
    private String comment;
    private LocalDateTime submittedAt;
}

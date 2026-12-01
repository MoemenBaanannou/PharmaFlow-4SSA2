package tn.esprit.pharmflow.campaignservice.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import tn.esprit.pharmflow.campaignservice.config.RabbitMQConfig;

import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class CampaignEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    public void publishCampaignCreated(String campaignId, String title) {
        send(RabbitMQConfig.QUEUE_CAMPAIGN_CREATED, Map.of("campaignId", campaignId, "title", title));
    }

    public void publishCampaignUpdated(String campaignId, String status) {
        send(RabbitMQConfig.QUEUE_CAMPAIGN_UPDATED, Map.of("campaignId", campaignId, "status", status));
    }

    public void publishEventCreated(String eventId, String campaignId, String title) {
        send(RabbitMQConfig.QUEUE_EVENT_CREATED, Map.of("eventId", eventId, "campaignId", campaignId, "title", title));
    }

    public void publishRegistrationConfirmed(String registrationId, String eventId, String participantId) {
        send(RabbitMQConfig.QUEUE_REGISTRATION_CONFIRMED, Map.of(
                "registrationId", registrationId,
                "eventId", eventId,
                "participantId", participantId
        ));
    }

    private void send(String routingKey, Object payload) {
        try {
            rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE, routingKey, payload);
        } catch (Exception e) {
            log.warn("RabbitMQ publish skipped ({}): {}", routingKey, e.getMessage());
        }
    }
}

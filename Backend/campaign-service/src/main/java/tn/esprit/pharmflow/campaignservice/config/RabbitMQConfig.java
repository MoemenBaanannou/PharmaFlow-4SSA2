package tn.esprit.pharmflow.campaignservice.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class RabbitMQConfig {

    public static final String EXCHANGE = "campaign.exchange";
    public static final String QUEUE_CAMPAIGN_CREATED = "campaign.created";
    public static final String QUEUE_CAMPAIGN_UPDATED = "campaign.updated";
    public static final String QUEUE_EVENT_CREATED = "event.created";
    public static final String QUEUE_REGISTRATION_CONFIRMED = "registration.confirmed";

    @Bean
    public TopicExchange campaignExchange() {
        return new TopicExchange(EXCHANGE);
    }

    @Bean
    public Queue campaignCreatedQueue() {
        return new Queue(QUEUE_CAMPAIGN_CREATED, true);
    }

    @Bean
    public Queue campaignUpdatedQueue() {
        return new Queue(QUEUE_CAMPAIGN_UPDATED, true);
    }

    @Bean
    public Queue eventCreatedQueue() {
        return new Queue(QUEUE_EVENT_CREATED, true);
    }

    @Bean
    public Queue registrationConfirmedQueue() {
        return new Queue(QUEUE_REGISTRATION_CONFIRMED, true);
    }

    @Bean
    public Binding bindingCampaignCreated(Queue campaignCreatedQueue, TopicExchange campaignExchange) {
        return BindingBuilder.bind(campaignCreatedQueue).to(campaignExchange).with(QUEUE_CAMPAIGN_CREATED);
    }

    @Bean
    public Binding bindingCampaignUpdated(Queue campaignUpdatedQueue, TopicExchange campaignExchange) {
        return BindingBuilder.bind(campaignUpdatedQueue).to(campaignExchange).with(QUEUE_CAMPAIGN_UPDATED);
    }

    @Bean
    public Binding bindingEventCreated(Queue eventCreatedQueue, TopicExchange campaignExchange) {
        return BindingBuilder.bind(eventCreatedQueue).to(campaignExchange).with(QUEUE_EVENT_CREATED);
    }

    @Bean
    public Binding bindingRegistrationConfirmed(Queue registrationConfirmedQueue, TopicExchange campaignExchange) {
        return BindingBuilder.bind(registrationConfirmedQueue).to(campaignExchange).with(QUEUE_REGISTRATION_CONFIRMED);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new Jackson2JsonMessageConverter();
    }
}

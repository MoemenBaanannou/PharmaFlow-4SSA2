package tn.esprit.pharmflow.userservice.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "user.messaging.enabled", matchIfMissing = true)
class UserEvents {

    static final String ROUTING_KEY = "user.utilisateur-desactive";

    @Bean
    TopicExchange userEventsExchange(@Value("${pharmflow.rabbitmq.events-exchange:pharmflow.events}") String name) {
        return new TopicExchange(name);
    }

    @Bean
    Queue campaignUserDeactivated() {
        return new Queue("campaign.utilisateur-desactive", true);
    }

    @Bean
    Binding campaignUserDeactivationBinding(Queue campaignUserDeactivated, TopicExchange userEventsExchange) {
        return BindingBuilder.bind(campaignUserDeactivated).to(userEventsExchange).with(ROUTING_KEY);
    }
}

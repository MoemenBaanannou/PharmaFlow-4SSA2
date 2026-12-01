package tn.esprit.pharmflow.emergencyservice.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration(proxyBeanMethods = false)
class EmergencyRabbitConfiguration {

    static final String EXCHANGE = "pharmflow.events";
    static final String URGENCE_OUVERTE_KEY = "emergency.urgence-ouverte";
    static final String URGENCE_OUVERTE_QUEUE = "notification.urgence-ouverte";

    @Bean
    TopicExchange pharmflowEventsExchange() {
        return new TopicExchange(EXCHANGE);
    }

    @Bean
    Queue urgenceOuverteQueue() {
        return QueueBuilder.durable(URGENCE_OUVERTE_QUEUE).build();
    }

    @Bean
    Binding urgenceOuverteBinding(Queue urgenceOuverteQueue, TopicExchange pharmflowEventsExchange) {
        return BindingBuilder.bind(urgenceOuverteQueue).to(pharmflowEventsExchange).with(URGENCE_OUVERTE_KEY);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableScheduling
    @ConditionalOnProperty(name = "emergency.messaging.publish-enabled", matchIfMissing = true)
    static class OutboxScheduling {
    }
}

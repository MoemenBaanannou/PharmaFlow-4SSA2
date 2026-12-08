package tn.esprit.pharmflow.emergencyservice.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration(proxyBeanMethods = false)
class EmergencyRabbitConfiguration {

    static final String URGENCE_OUVERTE_KEY = "emergency.urgence-ouverte";

    @Bean
    TopicExchange pharmflowEventsExchange(@Value("${pharmflow.rabbitmq.events-exchange:pharmflow.events}") String exchange) {
        return new TopicExchange(exchange);
    }

    @Bean
    Queue urgenceOuverteQueue(
            @Value("${pharmflow.rabbitmq.urgence-ouverte-queue:notification.urgence-ouverte}") String queue) {
        return QueueBuilder.durable(queue).build();
    }

    @Bean
    Binding urgenceOuverteBinding(@Qualifier("urgenceOuverteQueue") Queue queue,
            @Qualifier("pharmflowEventsExchange") TopicExchange exchange) {
        return BindingBuilder.bind(queue).to(exchange).with(URGENCE_OUVERTE_KEY);
    }

    @Bean
    TopicExchange orderEventsExchange(@Value("${pharmaflow.rabbitmq.exchange:pharmaflow.exchange}") String exchange) {
        return new TopicExchange(exchange);
    }

    @Bean
    Queue commandeReceptionneeQueue(
            @Value("${emergency.messaging.commande-receptionnee-queue:emergency.commande-receptionnee}") String queue) {
        return QueueBuilder.durable(queue).build();
    }

    @Bean
    Binding commandeReceptionneeBinding(
            @Qualifier("commandeReceptionneeQueue") Queue queue,
            @Qualifier("orderEventsExchange") TopicExchange exchange,
            @Value("${pharmaflow.rabbitmq.commande-receptionnee-routing-key:commande.receptionnee}") String routingKey) {
        return BindingBuilder.bind(queue).to(exchange).with(routingKey);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableScheduling
    @ConditionalOnProperty(name = "emergency.messaging.publish-enabled", matchIfMissing = true)
    static class OutboxScheduling {
    }
}

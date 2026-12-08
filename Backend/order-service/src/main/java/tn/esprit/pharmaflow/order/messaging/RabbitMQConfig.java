package tn.esprit.pharmaflow.order.messaging;

import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
public class RabbitMQConfig {

    @Value("${pharmaflow.rabbitmq.exchange:pharmaflow.exchange}")
    private String exchangeName;

    @Value("${pharmaflow.rabbitmq.commande-confirmee-queue:commande.confirmee.queue}")
    private String commandeConfirmeeQueueName;

    @Value("${pharmaflow.rabbitmq.commande-confirmee-routing-key:commande.confirmee}")
    private String commandeConfirmeeRoutingKey;

    @Value("${pharmaflow.rabbitmq.livraison-receptionnee-queue:livraison.receptionnee.queue}")
    private String livraisonReceptionneeQueueName;

    @Value("${pharmaflow.rabbitmq.livraison-receptionnee-routing-key:livraison.receptionnee}")
    private String livraisonReceptionneeRoutingKey;

    @Bean
    public TopicExchange pharmaflowExchange() {
        return new TopicExchange(exchangeName, true, false);
    }

    @Bean
    public Queue commandeConfirmeeQueue() {
        return QueueBuilder.durable(commandeConfirmeeQueueName).build();
    }

    @Bean
    public Queue livraisonReceptionneeQueue() {
        return QueueBuilder.durable(livraisonReceptionneeQueueName).build();
    }

    @Bean
    public Binding commandeConfirmeeBinding(Queue commandeConfirmeeQueue, TopicExchange pharmaflowExchange) {
        return BindingBuilder.bind(commandeConfirmeeQueue)
                .to(pharmaflowExchange)
                .with(commandeConfirmeeRoutingKey);
    }

    @Bean
    public Binding livraisonReceptionneeBinding(Queue livraisonReceptionneeQueue, TopicExchange pharmaflowExchange) {
        return BindingBuilder.bind(livraisonReceptionneeQueue)
                .to(pharmaflowExchange)
                .with(livraisonReceptionneeRoutingKey);
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory, MessageConverter jsonMessageConverter) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(jsonMessageConverter);
        template.setMandatory(true);
        return template;
    }

    @Configuration(proxyBeanMethods = false)
    @EnableScheduling
    @ConditionalOnProperty(name = "order.messaging.publish-enabled", matchIfMissing = true)
    static class OutboxScheduling {
    }
}

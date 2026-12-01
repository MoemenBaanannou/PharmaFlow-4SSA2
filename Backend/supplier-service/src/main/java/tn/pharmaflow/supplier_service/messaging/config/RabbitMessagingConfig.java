package tn.pharmaflow.supplier_service.messaging.config;

import java.time.Clock;
import java.time.Duration;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerContainerFactory;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import jakarta.validation.Validator;
import tools.jackson.databind.json.JsonMapper;
import tn.pharmaflow.supplier_service.messaging.consumer.*;
import tn.pharmaflow.supplier_service.messaging.outbox.*;
import tn.pharmaflow.supplier_service.messaging.producer.RabbitOffrePublisher;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "supplier.messaging", name = "enabled", havingValue = "true")
@EnableRabbit
@EnableScheduling
public class RabbitMessagingConfig {
    @Bean
    @ConditionalOnProperty(prefix = "supplier.messaging", name = "declare-topology",
            havingValue = "true", matchIfMissing = true)
    public Declarables topologieSupplier(MessagingProperties p) {
        var offres = new TopicExchange(p.exchangeOffres(), true, false);
        var order = new TopicExchange(p.exchangeOrder(), true, false);
        var dlx = new DirectExchange(p.deadLetterExchange(), true, false);
        var entree = QueueBuilder.durable(p.queueAnnulation())
                .deadLetterExchange(p.deadLetterExchange()).deadLetterRoutingKey(p.deadLetterRoutingKey()).build();
        var dlq = QueueBuilder.durable(p.deadLetterQueue()).build();
        return new Declarables(offres, order, dlx, entree, dlq,
                BindingBuilder.bind(entree).to(order).with(p.routingAnnulation()),
                BindingBuilder.bind(dlq).to(dlx).with(p.deadLetterRoutingKey()));
    }

    @Bean
    public RabbitTemplate supplierRabbitTemplate(ConnectionFactory connexion, Environment env) {
        if (env.getProperty("spring.rabbitmq.username", "").isBlank()
                || env.getProperty("spring.rabbitmq.password", "").isBlank()) {
            throw new IllegalStateException("Definir RABBITMQ_USERNAME et RABBITMQ_PASSWORD avant d'activer la messagerie.");
        }
        var template = new RabbitTemplate(connexion);
        template.setMandatory(true);
        return template;
    }

    @Bean
    public SimpleRabbitListenerContainerFactory supplierRabbitListenerFactory(ConnectionFactory connexion, Environment env) {
        var factory = new SimpleRabbitListenerContainerFactory();
        factory.setConnectionFactory(connexion);
        factory.setAcknowledgeMode(AcknowledgeMode.AUTO);
        factory.setDefaultRequeueRejected(false);
        factory.setMissingQueuesFatal(false);
        factory.setPrefetchCount(10);
        factory.setConcurrentConsumers(1);
        factory.setAutoStartup(env.getProperty("spring.rabbitmq.listener.simple.auto-startup", Boolean.class, true));
        return factory;
    }

    @Bean
    public RabbitOffrePublisher rabbitOffrePublisher(RabbitTemplate rabbit, MessagingProperties p) {
        return new RabbitOffrePublisher(rabbit, p);
    }

    @Bean
    public CommandeAnnuleeListener commandeAnnuleeListener(AnnulationCommandeService service, JsonMapper json,
            Validator validator, MessagingProperties p) {
        var policy = RetryPolicy.builder().maxRetries(p.consumerMaxRetries())
                .delay(Duration.ofMillis(p.consumerRetryMillis())).excludes(MessageMetierException.class).build();
        return new CommandeAnnuleeListener(service, json, validator, new RetryTemplate(policy));
    }

    @Bean
    public OutboxScheduler outboxScheduler(OutboxRepository outbox, PublicationOutboxService publication,
            MessagingProperties p, Clock horloge) {
        return new OutboxScheduler(outbox, publication, p, horloge);
    }
}

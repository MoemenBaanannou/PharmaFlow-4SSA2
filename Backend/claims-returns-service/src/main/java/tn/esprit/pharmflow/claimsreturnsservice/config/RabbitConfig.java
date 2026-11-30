package tn.esprit.pharmflow.claimsreturnsservice.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** Topic exchange shared by PharmaFlow, and the queue this service consumes. */
@Configuration
@Profile("!local")
public class RabbitConfig {

    public static final String EXCHANGE = "pharmaflow.events";
    public static final String QUEUE_LIVRAISON_RECEPTIONNEE = "claims.livraison-receptionnee";
    public static final String RK_LIVRAISON_RECEPTIONNEE = "delivery.livraison.receptionnee";

    @Bean
    public TopicExchange pharmaflowExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    public Queue livraisonReceptionneeQueue() {
        return QueueBuilder.durable(QUEUE_LIVRAISON_RECEPTIONNEE).build();
    }

    @Bean
    public Binding livraisonReceptionneeBinding(Queue livraisonReceptionneeQueue, TopicExchange pharmaflowExchange) {
        return BindingBuilder.bind(livraisonReceptionneeQueue).to(pharmaflowExchange).with(RK_LIVRAISON_RECEPTIONNEE);
    }

    /** JSON messages (Jackson 3, java.time supported out of the box). */
    @Bean
    public MessageConverter jsonMessageConverter() {
        return new JacksonJsonMessageConverter();
    }
}

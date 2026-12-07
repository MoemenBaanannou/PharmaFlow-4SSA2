package tn.pharmaflow.supplier_service.messaging;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.*;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.scheduling.TaskScheduler;
import java.time.Clock;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.mock.env.MockEnvironment;
import tools.jackson.databind.json.JsonMapper;
import tn.pharmaflow.supplier_service.exception.ConflitConcurrenceException;
import tn.pharmaflow.supplier_service.messaging.config.*;
import tn.pharmaflow.supplier_service.messaging.consumer.*;
import tn.pharmaflow.supplier_service.messaging.event.CommandeAnnuleeEvent;
import tn.pharmaflow.supplier_service.messaging.outbox.*;
import tn.pharmaflow.supplier_service.messaging.producer.RabbitOffrePublisher;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RabbitMessagingTests {
    private final JsonMapper json = JsonMapper.builder().findAndAddModules().build();
    private ValidatorFactory validation;

    @BeforeEach void ouvrirValidation() { validation = Validation.buildDefaultValidatorFactory(); }
    @AfterEach void fermerValidation() { validation.close(); }

    private MessagingProperties p() {
        return new MessagingProperties("supplier.provisoire.events", "supplier.provisoire.order.events",
                "offre.modifiee.v1", "commande.annulee.v1", "supplier.commandes-annulees.v1",
                "supplier.dlx", "supplier.commandes-annulees.dlq", "supplier.commande.annulee.rejetee",
                20, 5, 2000, 10, 2, 0, 300000);
    }

    private OutboxMessage message() {
        return new OutboxMessage(UUID.randomUUID(), UUID.randomUUID(), "{\"schemaVersion\":1}", Instant.now());
    }

    @Test void publicationAttendAckEtTransmetUnJsonPersistantAvecEventIdStable() {
        RabbitTemplate rabbit = mock(RabbitTemplate.class);
        OutboxMessage outbox = message();
        doAnswer(appel -> {
            Message amqp = appel.getArgument(2);
            CorrelationData correlation = appel.getArgument(3);
            assertEquals(outbox.getPayload(), new String(amqp.getBody(), StandardCharsets.UTF_8));
            assertEquals(outbox.getId().toString(), amqp.getMessageProperties().getMessageId());
            assertEquals(MessageDeliveryMode.PERSISTENT, amqp.getMessageProperties().getDeliveryMode());
            assertEquals("application/json", amqp.getMessageProperties().getContentType());
            correlation.getFuture().complete(new CorrelationData.Confirm(true, null));
            return null;
        }).when(rabbit).send(eq(p().exchangeOffres()), eq(p().routingOffre()), any(Message.class), any(CorrelationData.class));
        assertDoesNotThrow(() -> new RabbitOffrePublisher(rabbit, p()).publier(outbox));
    }

    @Test void nackRetourNonRouteEtTimeoutNeSontPasDesPublicationsReussies() {
        for (String cas : new String[]{"nack", "retour", "timeout"}) {
            RabbitTemplate rabbit = mock(RabbitTemplate.class);
            doAnswer(appel -> {
                CorrelationData correlation = appel.getArgument(3);
                if (cas.equals("retour")) {
                    correlation.setReturned(new ReturnedMessage(appel.getArgument(2), 312, "NO_ROUTE", p().exchangeOffres(), p().routingOffre()));
                }
                if (!cas.equals("timeout")) correlation.getFuture().complete(new CorrelationData.Confirm(!cas.equals("nack"), null));
                return null;
            }).when(rabbit).send(anyString(), anyString(), any(Message.class), any(CorrelationData.class));
            assertThrows(AmqpException.class, () -> new RabbitOffrePublisher(rabbit, p()).publier(message()), cas);
        }
    }

    @Test void indisponibiliteDuBrokerEstRemonteeAuWorkerOutbox() {
        RabbitTemplate rabbit = mock(RabbitTemplate.class);
        doThrow(new AmqpException("Connexion simulee indisponible")).when(rabbit)
                .send(anyString(), anyString(), any(Message.class), any(CorrelationData.class));
        assertThrows(AmqpException.class, () -> new RabbitOffrePublisher(rabbit, p()).publier(message()));
    }

    private CommandeAnnuleeEvent evenement() {
        return new CommandeAnnuleeEvent(UUID.randomUUID(), UUID.randomUUID(), Instant.parse("2026-11-30T12:00:00Z"), 1);
    }

    private Message amqp(String contenu) {
        return MessageBuilder.withBody(contenu.getBytes(StandardCharsets.UTF_8)).setContentType("application/json").build();
    }

    private CommandeAnnuleeListener listener(AnnulationCommandeService service) {
        var politique = RetryPolicy.builder().maxRetries(2).delay(Duration.ZERO).excludes(MessageMetierException.class).build();
        return new CommandeAnnuleeListener(service, json, validation.getValidator(), new RetryTemplate(politique));
    }

    @Test void listenerDecodeLeContratSansUtiliserLesEnTetesDeTypeJava() {
        var service = mock(AnnulationCommandeService.class);
        var evenement = evenement();
        var message = amqp(json.writeValueAsString(evenement));
        message.getMessageProperties().setHeader("__TypeId__", "classe.non.autorisee");
        listener(service).recevoir(message);
        verify(service).traiter(evenement);
    }

    @Test void messagesInvalidesEtVersionInconnueSontRejetesSansAppelMetier() {
        var service = mock(AnnulationCommandeService.class);
        var mauvaisSchema = new CommandeAnnuleeEvent(UUID.randomUUID(), UUID.randomUUID(), Instant.now(), 2);
        for (String corps : new String[]{"{", "null", "{}", json.writeValueAsString(mauvaisSchema), "x".repeat(65537)}) {
            assertThrows(AmqpRejectAndDontRequeueException.class, () -> listener(service).recevoir(amqp(corps)));
        }
        var texte = MessageBuilder.withBody("{}".getBytes(StandardCharsets.UTF_8)).setContentType("text/plain").build();
        assertThrows(AmqpRejectAndDontRequeueException.class, () -> listener(service).recevoir(texte));
        verifyNoInteractions(service);
    }

    @Test void conflitConfirmeeEstRejeteSansRetryNiLiberationForcee() {
        var service = mock(AnnulationCommandeService.class);
        when(service.traiter(any())).thenThrow(new MessageMetierException("ANNULATION_CONFIRMEE_A_ARBITRER"));
        assertThrows(AmqpRejectAndDontRequeueException.class,
                () -> listener(service).recevoir(amqp(json.writeValueAsString(evenement()))));
        verify(service, times(1)).traiter(any());
    }

    @Test void conflitOptimistePeutEtreRetenteDansUnNouvelAppelDeService() {
        var service = mock(AnnulationCommandeService.class);
        when(service.traiter(any())).thenThrow(new ConflitConcurrenceException()).thenReturn(1);
        listener(service).recevoir(amqp(json.writeValueAsString(evenement())));
        verify(service, times(2)).traiter(any());
    }

    @Test void pannePersistanteEstRejeteeApresTroisTentativesSansRequeue() {
        var service = mock(AnnulationCommandeService.class);
        when(service.traiter(any())).thenThrow(new IllegalStateException("Panne simulee"));
        assertThrows(AmqpRejectAndDontRequeueException.class,
                () -> listener(service).recevoir(amqp(json.writeValueAsString(evenement()))));
        verify(service, times(3)).traiter(any());
    }

    @Test void topologieProvisoireNeCreeQueLesQueuesSupplierEtUneDlqSansBoucle() {
        var topologie = new RabbitMessagingConfig().topologieSupplier(p());
        var queues = topologie.getDeclarablesByType(org.springframework.amqp.core.Queue.class);
        assertEquals(2, queues.size());
        var entree = queues.stream().filter(q -> q.getName().equals(p().queueAnnulation())).findFirst().orElseThrow();
        var dlq = queues.stream().filter(q -> q.getName().equals(p().deadLetterQueue())).findFirst().orElseThrow();
        assertTrue(entree.isDurable());
        assertTrue(dlq.isDurable());
        assertEquals(p().deadLetterExchange(), entree.getArguments().get("x-dead-letter-exchange"));
        assertFalse(dlq.getArguments().containsKey("x-dead-letter-exchange"));
        assertEquals(2, topologie.getDeclarablesByType(Binding.class).size());
    }

    @Test void desactivationDuModuleNeCreeNiListenerNiPublisherNiTopologie() {
        new ApplicationContextRunner().withUserConfiguration(RabbitMessagingConfig.class)
                .withPropertyValues("supplier.messaging.enabled=false").run(contexte -> {
                    assertNull(contexte.getStartupFailure());
                    assertTrue(contexte.getBeansOfType(CommandeAnnuleeListener.class).isEmpty());
                    assertTrue(contexte.getBeansOfType(OutboxScheduler.class).isEmpty());
                    assertTrue(contexte.getBeansOfType(RabbitTemplate.class).isEmpty());
                    assertTrue(contexte.getBeansOfType(Declarables.class).isEmpty());
                });
        assertThrows(IllegalStateException.class, () -> new RabbitMessagingConfig()
                .supplierRabbitTemplate(mock(ConnectionFactory.class), new MockEnvironment()));
    }

    @Test void activationEnregistreVraimentLeListenerSansContacterUnBrokerDansCeTest() {
        var connexion = mock(ConnectionFactory.class);
        var scheduler = mock(TaskScheduler.class);
        new ApplicationContextRunner().withUserConfiguration(RabbitMessagingConfig.class)
                .withPropertyValues("supplier.messaging.enabled=true", "spring.rabbitmq.username=compte_fictif",
                        "spring.rabbitmq.password=valeur_fictive", "spring.rabbitmq.listener.simple.auto-startup=false")
                .withBean(ConnectionFactory.class, () -> connexion)
                .withBean(MessagingProperties.class, this::p)
                .withBean(AnnulationCommandeService.class, () -> mock(AnnulationCommandeService.class))
                .withBean(OutboxRepository.class, () -> mock(OutboxRepository.class))
                .withBean(PublicationOutboxService.class, () -> mock(PublicationOutboxService.class))
                .withBean(JsonMapper.class, () -> json)
                .withBean(jakarta.validation.Validator.class, () -> validation.getValidator())
                .withBean(Clock.class, Clock::systemUTC)
                .withBean("taskScheduler", TaskScheduler.class, () -> scheduler)
                .run(contexte -> {
                    assertNull(contexte.getStartupFailure());
                    var registry = contexte.getBean(RabbitListenerEndpointRegistry.class);
                    assertEquals(1, registry.getListenerContainers().size());
                    assertFalse(registry.getListenerContainers().iterator().next().isRunning());
                    assertEquals(1, contexte.getBeansOfType(OutboxScheduler.class).size());
                    verify(connexion, never()).createConnection();
                });
    }
}

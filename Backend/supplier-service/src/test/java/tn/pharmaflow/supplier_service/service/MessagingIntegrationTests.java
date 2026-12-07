package tn.pharmaflow.supplier_service.service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import jakarta.validation.Validator;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.*;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.amqp.core.MessageBuilder;
import tools.jackson.databind.json.JsonMapper;
import tn.pharmaflow.supplier_service.entity.*;
import tn.pharmaflow.supplier_service.enums.StatutReservation;
import tn.pharmaflow.supplier_service.exception.BusinessException;
import tn.pharmaflow.supplier_service.messaging.config.MessagingProperties;
import tn.pharmaflow.supplier_service.messaging.consumer.*;
import tn.pharmaflow.supplier_service.messaging.event.*;
import tn.pharmaflow.supplier_service.messaging.inbox.InboxRepository;
import tn.pharmaflow.supplier_service.messaging.outbox.*;

import static org.junit.jupiter.api.Assertions.*;

@Import({HorlogeTestConfig.class, MessagingIntegrationTests.PublisherConfig.class})
@TestPropertySource(properties = {"supplier.messaging.publication-max-attempts=3",
        "supplier.messaging.publication-retry-millis=1000",
        "supplier.messaging.publication-retry-max-millis=1000"})
class MessagingIntegrationTests extends SupportIntegrationService {
    @Autowired private ReservationOffreService reservations;
    @Autowired private AnnulationCommandeService annulations;
    @Autowired private OutboxRepository outbox;
    @Autowired private InboxRepository inbox;
    @Autowired private PublicationOutboxService publication;
    @Autowired private MessagingProperties proprietes;
    @Autowired private HorlogeTestConfig.HorlogeMutable horloge;
    @Autowired private PublisherSimule publisher;
    @Autowired private JsonMapper json;
    @Autowired private Validator validator;
    private final List<UUID> recus = new ArrayList<>();

    @TestConfiguration(proxyBeanMethods = false)
    static class PublisherConfig {
        @Bean PublisherSimule publisherSimule() { return new PublisherSimule(); }
    }
    static class PublisherSimule implements OffreEventPublisher {
        final AtomicBoolean indisponible = new AtomicBoolean();
        final AtomicInteger appels = new AtomicInteger();
        final List<UUID> publies = new CopyOnWriteArrayList<>();
        @Override public void publier(OutboxMessage message) {
            appels.incrementAndGet();
            if (indisponible.get()) throw new IllegalStateException("Broker simule indisponible");
            publies.add(message.getId());
        }
    }

    @BeforeEach void initialiser() {
        horloge.reinitialiser();
        publisher.indisponible.set(false);
        publisher.appels.set(0);
        publisher.publies.clear();
    }

    @AfterEach void nettoyerLesMessagesDeCesFixtures() {
        new TransactionTemplate(transactionManager).executeWithoutResult(statut -> {
            inbox.deleteAllById(recus);
            for (UUID offre : offresCreees) outbox.deleteAll(outbox.findByOffreId(offre));
            outbox.flush();
        });
    }

    private ReservationOffre reserver(OffreProduit offre, UUID commande, int quantite) {
        return reservations.creerReservation(offre.getId(), commande, quantite, UUID.randomUUID().toString(),
                LocalDateTime.now(horloge).plusMinutes(15));
    }

    private CommandeAnnuleeEvent evenement(UUID commande) {
        UUID id = UUID.randomUUID();
        recus.add(id);
        return new CommandeAnnuleeEvent(id, commande, horloge.instant(), 1);
    }

    private OutboxMessage modifierPrix(OffreProduit offre) {
        offres.modifierPrix(offre.getId(), fournisseur, offre.getVersion(), new BigDecimal("14.0000"));
        return outbox.findByOffreId(offre.getId()).get(0);
    }

    private PublicationOutboxService nouveauWorker() {
        var beans = new StaticListableBeanFactory(Map.of("publisher", publisher));
        return new PublicationOutboxService(outbox, beans.getBeanProvider(OffreEventPublisher.class), proprietes, horloge);
    }

    @Test void modificationEffectiveProduitUnEvenementCompletEtUnNoopNEnProduitPas() {
        var offre = nouvelleOffre(100);
        assertTrue(outbox.findByOffreId(offre.getId()).isEmpty());
        var modifiee = offres.modifierOffre(offre.getId(), fournisseur, offre.getVersion(),
                new BigDecimal("14.0000"), "TND", 90);
        var messages = outbox.findByOffreId(offre.getId());
        assertEquals(1, messages.size());
        var event = json.readValue(messages.get(0).getPayload(), OffreModifieeEvent.class);
        assertEquals(messages.get(0).getId(), event.eventId());
        assertEquals(offre.getId(), event.offreId());
        assertEquals(fournisseur, event.fournisseurUserId());
        assertEquals(List.of("prixUnitaire", "devise", "quantiteDisponible"), event.champsModifies());
        assertEquals(1, event.schemaVersion());
        assertEquals(horloge.instant(), event.dateEvenement());
        offres.modifierOffre(offre.getId(), fournisseur, modifiee.getVersion(), new BigDecimal("14.0000"), "TND", 90);
        assertEquals(1, outbox.findByOffreId(offre.getId()).size());
        assertEquals(0, publisher.appels.get());
    }

    @Test void lesReservationsEmettentLeStockSansDoublonSurRejeuOuDoubleLiberation() {
        var offre = nouvelleOffre(100);
        var reservation = reserver(offre, UUID.randomUUID(), 20);
        reservations.creerReservation(offre.getId(), reservation.getCommandeIdExterne(), 20,
                reservation.getCleIdempotence(), reservation.getExpireLe());
        reservations.libererReservation(reservation.getId());
        reservations.libererReservation(reservation.getId());
        assertEquals(2, outbox.findByOffreId(offre.getId()).size());
        assertEquals(100, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test void rollbackMetierAnnuleAussiLoutboxSansAppelerLeBroker() {
        var offre = nouvelleOffre(100);
        assertThrows(IllegalStateException.class, () -> new TransactionTemplate(transactionManager).executeWithoutResult(statut -> {
            offres.modifierPrix(offre.getId(), fournisseur, offre.getVersion(), new BigDecimal("99.0000"));
            outbox.flush();
            throw new IllegalStateException("Rollback demande par le test");
        }));
        assertTrue(outbox.findByOffreId(offre.getId()).isEmpty());
        assertEquals(0, new BigDecimal("12.5000").compareTo(offres.consulterOffre(offre.getId()).getPrixUnitaire()));
        assertEquals(0, publisher.appels.get());
    }

    @Test @Timeout(20) void uneAutreTransactionNeVoitPasUneOutboxNonCommitee() throws Exception {
        var offre = nouvelleOffre(100);
        var executant = Executors.newSingleThreadExecutor();
        try {
            new TransactionTemplate(transactionManager).executeWithoutResult(statut -> {
                offres.modifierPrix(offre.getId(), fournisseur, offre.getVersion(), new BigDecimal("14.0000"));
                outbox.flush();
                try {
                    assertTrue(executant.submit(() -> outbox.findByOffreId(offre.getId()).isEmpty()).get(5, TimeUnit.SECONDS));
                } catch (Exception exception) { throw new IllegalStateException(exception); }
                statut.setRollbackOnly();
            });
        } finally { executant.shutdownNow(); }
        assertTrue(outbox.findByOffreId(offre.getId()).isEmpty());
    }

    @Test void publicationConfirmeeEstPersistanteEtUnSecondPassageNeRenvoieRien() {
        var offre = nouvelleOffre(100);
        var message = modifierPrix(offre);
        publication.publier(message.getId());
        publication.publier(message.getId());
        var resultat = outbox.findById(message.getId()).orElseThrow();
        assertEquals(OutboxMessage.Etat.PUBLIE, resultat.getEtat());
        assertEquals(1, resultat.getTentatives());
        assertNotNull(resultat.getPublieLe());
        assertEquals(List.of(message.getId()), publisher.publies);
    }

    @Test void brokerIndisponibleGardeLeMessageEtUnWorkerRecreeLeReprend() {
        var offre = nouvelleOffre(100);
        var message = modifierPrix(offre);
        publisher.indisponible.set(true);
        publication.publier(message.getId());
        assertEquals(OutboxMessage.Etat.EN_ATTENTE, outbox.findById(message.getId()).orElseThrow().getEtat());
        assertEquals(1, outbox.findById(message.getId()).orElseThrow().getTentatives());
        publication.publier(message.getId());
        assertEquals(1, publisher.appels.get(), "Pas de retry avant le delai persiste.");
        horloge.avancer(Duration.ofSeconds(1));
        publisher.indisponible.set(false);
        var nouveau = nouveauWorker();
        new TransactionTemplate(transactionManager).executeWithoutResult(statut -> nouveau.publier(message.getId()));
        assertEquals(OutboxMessage.Etat.PUBLIE, outbox.findById(message.getId()).orElseThrow().getEtat());
        assertEquals(2, outbox.findById(message.getId()).orElseThrow().getTentatives());
        assertEquals(List.of(message.getId()), publisher.publies);
    }

    @Test void tentativesEpuiseesBloquentLeMessageSansLePerdre() {
        var offre = nouvelleOffre(100);
        var message = modifierPrix(offre);
        publisher.indisponible.set(true);
        for (int tentative = 0; tentative < 4; tentative++) {
            publication.publier(message.getId());
            horloge.avancer(Duration.ofSeconds(1));
        }
        var resultat = outbox.findById(message.getId()).orElseThrow();
        assertEquals(OutboxMessage.Etat.BLOQUE, resultat.getEtat());
        assertEquals(3, publisher.appels.get());
        assertFalse(outbox.findByEtatAndProchaineTentativeLessThanEqualOrderByCreeLeAsc(
                OutboxMessage.Etat.EN_ATTENTE, horloge.instant(), PageRequest.of(0, 100)).stream()
                .anyMatch(m -> m.getId().equals(message.getId())));
    }

    @Test void ackSuiviDunRollbackSqlPeutCreerUnDoublonMaisGardeLeMemeEventId() {
        var offre = nouvelleOffre(100);
        var message = modifierPrix(offre);
        var worker = nouveauWorker();
        assertThrows(IllegalStateException.class, () -> new TransactionTemplate(transactionManager).executeWithoutResult(statut -> {
            worker.publier(message.getId());
            throw new IllegalStateException("Simulation crash apres ACK avant commit SQL");
        }));
        assertEquals(OutboxMessage.Etat.EN_ATTENTE, outbox.findById(message.getId()).orElseThrow().getEtat());
        publication.publier(message.getId());
        assertEquals(List.of(message.getId(), message.getId()), publisher.publies);
    }

    @Test void annulationLibereLesReservationsEtDeduplicationPersisteAvecLeStock() {
        var offre = nouvelleOffre(100);
        UUID commande = UUID.randomUUID();
        var premiere = reserver(offre, commande, 20);
        var seconde = reserver(offre, commande, 30);
        var event = evenement(commande);
        assertEquals(2, annulations.traiter(event));
        assertEquals(0, annulations.traiter(event));
        assertEquals(0, annulations.traiter(evenement(commande)));
        assertEquals(100, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
        assertEquals(StatutReservation.LIBEREE, reservations.consulterReservation(premiere.getId()).getStatut());
        assertEquals(StatutReservation.LIBEREE, reservations.consulterReservation(seconde.getId()).getStatut());
        assertTrue(inbox.existsById(event.eventId()));
        assertEquals(4, outbox.findByOffreId(offre.getId()).size());
    }

    @Test void uneConfirmeeEmpecheTouteAnnulationPartielleEtNeValidePasLinbox() {
        var offre = nouvelleOffre(100);
        UUID commande = UUID.randomUUID();
        var active = reserver(offre, commande, 20);
        var confirmee = reserver(offre, commande, 30);
        reservations.confirmerReservation(confirmee.getId());
        var event = evenement(commande);
        var erreur = assertThrows(MessageMetierException.class, () -> annulations.traiter(event));
        assertEquals("ANNULATION_CONFIRMEE_A_ARBITRER", erreur.getMessage());
        assertFalse(inbox.existsById(event.eventId()));
        assertEquals(StatutReservation.ACTIVE, reservations.consulterReservation(active.getId()).getStatut());
        assertEquals(50, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
        assertEquals(2, outbox.findByOffreId(offre.getId()).size());
    }

    @Test void unEventIdReutiliseAvecUnAutreContenuEstRefuse() {
        var offre = nouvelleOffre(100);
        UUID commande = UUID.randomUUID();
        reserver(offre, commande, 20);
        var event = evenement(commande);
        annulations.traiter(event);
        UUID autre = UUID.randomUUID();
        reserver(offre, autre, 10);
        var erreur = assertThrows(MessageMetierException.class, () -> annulations.traiter(
                new CommandeAnnuleeEvent(event.eventId(), autre, event.dateEvenement(), 1)));
        assertEquals("EVENT_ID_REUTILISE", erreur.getMessage());
        assertEquals(90, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }

    @Test void uneCommandeInconnueEstExpliciteEtNeLaissePasDeFauxRecu() {
        var event = evenement(UUID.randomUUID());
        var erreur = assertThrows(MessageMetierException.class, () -> annulations.traiter(event));
        assertEquals("COMMANDE_SANS_RESERVATION", erreur.getMessage());
        assertFalse(inbox.existsById(event.eventId()));
    }

    @Test void annulerUneReservationDejaArchiveeNeRestitueRien() {
        var offre = nouvelleOffre(100);
        UUID commande = UUID.randomUUID();
        var reservation = reserver(offre, commande, 20);
        reservations.supprimerReservation(reservation.getId(), reservation.getVersion());
        int avant = outbox.findByOffreId(offre.getId()).size();
        assertEquals(0, annulations.traiter(evenement(commande)));
        assertEquals(100, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
        assertEquals(avant, outbox.findByOffreId(offre.getId()).size());
    }

    @Test void echecSurUneReservationAnnuleAussiLesRestitutionsEtOutboxPrecedentes() {
        var a = nouvelleOffre(100);
        var b = nouvelleOffre(100);
        var premiere = a.getId().toString().compareTo(b.getId().toString()) < 0 ? a : b;
        var seconde = premiere == a ? b : a;
        UUID commande = UUID.randomUUID();
        var r1 = reserver(premiere, commande, 20);
        var r2 = reserver(seconde, commande, 20);
        offres.modifierQuantiteDisponible(seconde.getId(), fournisseur,
                offres.consulterOffre(seconde.getId()).getVersion(), Integer.MAX_VALUE);
        int avant = outbox.findByOffreId(premiere.getId()).size() + outbox.findByOffreId(seconde.getId()).size();
        var event = evenement(commande);
        assertThrows(BusinessException.class, () -> annulations.traiter(event));
        assertFalse(inbox.existsById(event.eventId()));
        assertEquals(80, offres.consulterOffre(premiere.getId()).getQuantiteDisponible());
        assertEquals(Integer.MAX_VALUE, offres.consulterOffre(seconde.getId()).getQuantiteDisponible());
        assertEquals(StatutReservation.ACTIVE, reservations.consulterReservation(r1.getId()).getStatut());
        assertEquals(StatutReservation.ACTIVE, reservations.consulterReservation(r2.getId()).getStatut());
        assertEquals(avant, outbox.findByOffreId(premiere.getId()).size() + outbox.findByOffreId(seconde.getId()).size());
    }

    @Test @Timeout(30) void deuxReceptionsConcurrentesNeRestituentQuuneFois() throws Exception {
        var offre = nouvelleOffre(100);
        UUID commande = UUID.randomUUID();
        reserver(offre, commande, 20);
        var event = evenement(commande);
        var retry = new RetryTemplate(RetryPolicy.builder().maxRetries(2).delay(Duration.ZERO)
                .excludes(MessageMetierException.class).build());
        var listener = new CommandeAnnuleeListener(annulations, json, validator, retry);
        var message = MessageBuilder.withBody(json.writeValueAsBytes(event)).setContentType("application/json").build();
        var pool = Executors.newFixedThreadPool(2);
        var barriere = new CyclicBarrier(2);
        Callable<Void> action = () -> { barriere.await(5, TimeUnit.SECONDS); listener.recevoir(message); return null; };
        try {
            var gauche = pool.submit(action);
            var droite = pool.submit(action);
            gauche.get(15, TimeUnit.SECONDS);
            droite.get(15, TimeUnit.SECONDS);
        } finally { pool.shutdownNow(); }
        assertEquals(100, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
        assertTrue(inbox.existsById(event.eventId()));
        assertEquals(2, outbox.findByOffreId(offre.getId()).size());
    }

    @Test @Timeout(30) void deuxWorkersPublientUneSeuleFoisLaLigneVerrouillee() throws Exception {
        var offre = nouvelleOffre(100);
        var message = modifierPrix(offre);
        var pool = Executors.newFixedThreadPool(2);
        var barriere = new CyclicBarrier(2);
        Callable<Void> action = () -> { barriere.await(5, TimeUnit.SECONDS); publication.publier(message.getId()); return null; };
        try {
            var gauche = pool.submit(action);
            var droite = pool.submit(action);
            gauche.get(15, TimeUnit.SECONDS);
            droite.get(15, TimeUnit.SECONDS);
        } finally { pool.shutdownNow(); }
        assertEquals(List.of(message.getId()), publisher.publies);
    }
}

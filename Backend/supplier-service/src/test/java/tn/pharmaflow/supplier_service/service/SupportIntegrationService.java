package tn.pharmaflow.supplier_service.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tn.pharmaflow.supplier_service.entity.OffreProduit;
import tn.pharmaflow.supplier_service.messaging.outbox.OutboxRepository;
import tn.pharmaflow.supplier_service.repository.OffreProduitRepository;
import tn.pharmaflow.supplier_service.repository.ReservationOffreRepository;

@SpringBootTest
@ActiveProfiles("dev")
abstract class SupportIntegrationService {
    @Autowired
    protected OffreProduitService offres;
    @Autowired
    protected OffreProduitRepository offreRepository;
    @Autowired
    protected ReservationOffreRepository reservationRepository;
    @Autowired
    protected OutboxRepository outboxRepository;
    @Autowired
    protected PlatformTransactionManager transactionManager;

    protected final UUID fournisseur = UUID.randomUUID();
    protected final List<UUID> offresCreees = new ArrayList<>();

    protected OffreProduit nouvelleOffre(int stock) {
        OffreProduit offre = offres.creerOffre(tn.pharmaflow.supplier_service.testconfig.IdsTest.medicament(), fournisseur,
                new BigDecimal("12.5000"), "EUR", stock);
        offresCreees.add(offre.getId());
        return offre;
    }

    @AfterEach
    void nettoyerUniquementLesDonneesDuTest() {
        new TransactionTemplate(transactionManager).executeWithoutResult(statut -> {
            for (UUID id : offresCreees) {
                reservationRepository.deleteAll(reservationRepository.findByOffre_Id(id));
                outboxRepository.deleteAll(outboxRepository.findByOffreId(id));
                reservationRepository.flush();
                offreRepository.findById(id).ifPresent(offreRepository::delete);
                offreRepository.flush();
            }
        });
    }
}

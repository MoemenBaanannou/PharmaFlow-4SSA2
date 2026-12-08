package tn.pharmaflow.order_service;

import java.math.BigDecimal;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import com.jayway.jsonpath.JsonPath;

import tn.esprit.pharmaflow.order.entity.Commande;
import tn.esprit.pharmaflow.order.event.LivraisonReceptionneeEvent;
import tn.esprit.pharmaflow.order.messaging.OrderRabbitService;
import tn.esprit.pharmaflow.order.repository.CommandeReceptionneeOutboxRepository;
import tn.esprit.pharmaflow.order.repository.CommandeRepository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "eureka.client.enabled=false",
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "order.messaging.publish-enabled=false",
        "spring.datasource.url=jdbc:h2:mem:order-receipt",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
@AutoConfigureMockMvc
class OrderServiceApplicationTests {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private CommandeRepository commandes;

    @Autowired
    private CommandeReceptionneeOutboxRepository receipts;

    @Autowired
    private OrderRabbitService rabbit;

    @Test
    void publishesTheOrderOpenApiDocument() throws Exception {
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.servers[0].url").value("/"))
                .andExpect(jsonPath("$.paths['/api/orders'].get").exists());
    }

    @Test
    void acceptsConcurrentRetriesAsOneOrderAndPersistsTheExactTerms() throws Exception {
        String terms = """
                {"propositionId":33,"pharmacieUserId":11,"offreId":42,"quantite":20,"prixUnitaire":8.7525}
                """;
        var workers = Executors.newFixedThreadPool(2);
        long orderId;
        try {
            var first = workers.submit(() -> submitUrgentOrder(terms));
            var second = workers.submit(() -> submitUrgentOrder(terms));
            orderId = first.get(10, TimeUnit.SECONDS);
            assertThat(second.get(10, TimeUnit.SECONDS)).isEqualTo(orderId);
        } finally {
            workers.shutdownNow();
        }
        mvc.perform(put("/api/orders/urgence/999").contentType(MediaType.APPLICATION_JSON)
                        .content(terms.replace("33", "34")))
                .andExpect(status().isConflict());

        new TransactionTemplate(transactionManager).executeWithoutResult(tx -> {
            var order = commandes.findById(orderId).orElseThrow();
            assertThat(order.getUrgenceId()).isEqualTo(999L);
            assertThat(order.getStatut()).isEqualTo("URGENTE");
            assertThat(order.getMontantTotal()).isEqualByComparingTo("175.0500");
            assertThat(order.getLignes()).singleElement().satisfies(line -> {
                assertThat(line.getOffreId()).isEqualTo(42L);
                assertThat(line.getPrixUnitaire()).isEqualByComparingTo(new BigDecimal("8.7525"));
            });
        });
    }

    private long submitUrgentOrder(String terms) throws Exception {
        var body = mvc.perform(put("/api/orders/urgence/999").contentType(MediaType.APPLICATION_JSON).content(terms))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    @Test
    void recordsOneReceiptForAnUrgentOrderEvenIfDeliveryIsRedelivered() {
        Commande commande = new Commande();
        commande.setPharmacieUserId(1L);
        commande.setUrgenceId(8L);
        commande.setStatut("URGENTE");
        Long id = commandes.save(commande).getId();

        LivraisonReceptionneeEvent delivery = new LivraisonReceptionneeEvent(id, "RECEPTIONNEE");
        rabbit.onLivraisonReceptionnee(delivery);
        rabbit.onLivraisonReceptionnee(delivery);

        assertThat(commandes.findById(id).orElseThrow().getStatut()).isEqualTo("LIVREE");
        new TransactionTemplate(transactionManager).executeWithoutResult(tx ->
                assertThat(receipts.findFirstByOrderByCommandeIdAscEventIdAsc()).isPresent());
        assertThat(receipts.findAll()).singleElement().satisfies(receipt -> {
            assertThat(receipt.getCommandeId()).isEqualTo(id);
            assertThat(receipt.getUrgenceId()).isEqualTo(8L);
        });
    }
}

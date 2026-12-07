package tn.pharmaflow.supplier_service.testconfig;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.Function;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tn.pharmaflow.supplier_service.client.InventoryClient;
import tn.pharmaflow.supplier_service.config.InventoryProperties;

// Cette configuration existe uniquement dans src/test et preserve les anciens tests.
@Configuration(proxyBeanMethods = false)
@Profile("dev")
public class InventoryTestConfig {
    @Bean
    @Primary
    public InventoryProperties proprietesInventorySimule() {
        return new InventoryProperties("http://inventory-simule.test", false, 1000, 2000);
    }

    @Bean
    @Primary
    public ClientSimule inventorySimule() {
        return new ClientSimule();
    }

    public static class ClientSimule implements InventoryClient {
        private final ConcurrentMap<Long, Function<Long, Boolean>> scenarios = new ConcurrentHashMap<>();

        public void definir(Long id, Function<Long, Boolean> scenario) {
            scenarios.put(id, scenario);
        }

        public void retirer(Long id) {
            scenarios.remove(id);
        }

        @Override
        public Boolean medicamentExiste(Long id) {
            if (TransactionSynchronizationManager.isActualTransactionActive()) {
                throw new AssertionError("Un appel Inventory ne doit pas etre fait dans une transaction MySQL active.");
            }
            // Par defaut, le medicament existe (reponse true du contrat /exists).
            return scenarios.getOrDefault(id, demande -> Boolean.TRUE).apply(id);
        }
    }
}

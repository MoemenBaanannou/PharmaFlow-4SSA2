package tn.pharmaflow.supplier_service.config;

import java.util.concurrent.TimeUnit;

import feign.Request;
import feign.Retryer;
import feign.codec.ErrorDecoder;
import org.springframework.context.annotation.Bean;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import feign.RequestInterceptor;
import tn.pharmaflow.supplier_service.security.InventoryBearerInterceptor;
import tools.jackson.databind.json.JsonMapper;
import tn.pharmaflow.supplier_service.client.InventoryErrorDecoder;

// Configuration reservee au contexte Feign Inventory, sans @Configuration globale.
public class InventoryFeignConfig {
    @Bean
    @ConditionalOnProperty(name = "inventory.oauth2.enabled", havingValue = "true")
    public RequestInterceptor inventoryBearerInterceptor(
            @Qualifier("inventoryAuthorizedClientManager") OAuth2AuthorizedClientManager manager) {
        return new InventoryBearerInterceptor(manager);
    }

    @Bean
    public Request.Options inventoryRequestOptions(InventoryProperties proprietes) {
        return new Request.Options(proprietes.connectTimeoutMillis(), TimeUnit.MILLISECONDS,
                proprietes.readTimeoutMillis(), TimeUnit.MILLISECONDS, false);
    }

    @Bean
    public Retryer inventoryRetryer() {
        return Retryer.NEVER_RETRY;
    }

    @Bean
    public ErrorDecoder inventoryErrorDecoder(JsonMapper json) {
        return new InventoryErrorDecoder(json);
    }
}

package tn.pharmaflow.supplier_service.security;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.core.OAuth2AuthorizationException;
import tn.pharmaflow.supplier_service.exception.InventoryException;

// Instancie uniquement dans le contexte Feign Inventory : aucun relais du JWT utilisateur.
public final class InventoryBearerInterceptor implements RequestInterceptor {
    private final OAuth2AuthorizedClientManager manager;
    public InventoryBearerInterceptor(OAuth2AuthorizedClientManager manager) { this.manager = manager; }

    @Override public void apply(RequestTemplate requete) {
        try {
            var client = manager.authorize(OAuth2AuthorizeRequest.withClientRegistrationId("inventory")
                    .principal("supplier-service").build());
            if (client == null || client.getAccessToken() == null) throw new IllegalStateException();
            requete.removeHeader("Authorization");
            requete.header("Authorization", "Bearer " + client.getAccessToken().getTokenValue());
        } catch (OAuth2AuthorizationException | IllegalStateException | IllegalArgumentException exception) {
            // Ne pas conserver de reponse du serveur OAuth susceptible de contenir des secrets.
            throw new InventoryException("INVENTORY_AUTH_INDISPONIBLE", 503, null,
                    "L'authentification technique Inventory est indisponible.");
        }
    }
}

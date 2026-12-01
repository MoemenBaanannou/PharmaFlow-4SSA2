package tn.pharmaflow.supplier_service.security;

import java.time.Duration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.security.oauth2.client.AuthorizedClientServiceOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.InMemoryOAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.ClientCredentialsOAuth2AuthorizedClientProvider;
import org.springframework.security.oauth2.client.endpoint.RestClientClientCredentialsTokenResponseClient;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.http.converter.OAuth2AccessTokenResponseHttpMessageConverter;
import org.springframework.security.oauth2.client.http.OAuth2ErrorResponseErrorHandler;
import org.springframework.web.client.RestClient;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(InventoryOAuthProperties.class)
public class InventoryOAuthConfig {
    @Bean("inventoryAuthorizedClientManager")
    @ConditionalOnProperty(name = "inventory.oauth2.enabled", havingValue = "true")
    public OAuth2AuthorizedClientManager inventoryAuthorizedClientManager(InventoryOAuthProperties proprietes,
            Environment environnement) {
        if (environnement.acceptsProfiles(Profiles.of("prod")) && !proprietes.tokenUri().startsWith("https://")) {
            throw new IllegalStateException("Le token endpoint Inventory doit utiliser HTTPS en prod.");
        }
        var inscription = ClientRegistration.withRegistrationId("inventory")
                .clientId(proprietes.clientId()).clientSecret(proprietes.clientSecret())
                .authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
                .tokenUri(proprietes.tokenUri()).scope(proprietes.scopes()).build();
        var inscriptions = new InMemoryClientRegistrationRepository(inscription);
        var manager = new AuthorizedClientServiceOAuth2AuthorizedClientManager(inscriptions,
                new InMemoryOAuth2AuthorizedClientService(inscriptions));
        var fabrique = new SimpleClientHttpRequestFactory();
        fabrique.setConnectTimeout(Duration.ofSeconds(2)); fabrique.setReadTimeout(Duration.ofSeconds(2));
        var reponses = new RestClientClientCredentialsTokenResponseClient();
        reponses.setRestClient(RestClient.builder().requestFactory(fabrique)
                .configureMessageConverters(converters -> converters.disableDefaults()
                        .addCustomConverter(new org.springframework.http.converter.FormHttpMessageConverter())
                        .addCustomConverter(new OAuth2AccessTokenResponseHttpMessageConverter()))
                .defaultStatusHandler(new OAuth2ErrorResponseErrorHandler()).build());
        var fournisseur = new ClientCredentialsOAuth2AuthorizedClientProvider();
        fournisseur.setAccessTokenResponseClient(reponses);
        manager.setAuthorizedClientProvider(fournisseur);
        return manager;
    }
}

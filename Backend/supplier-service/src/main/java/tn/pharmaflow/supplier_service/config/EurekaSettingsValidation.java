package tn.pharmaflow.supplier_service.config;

import java.net.URI;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.support.BeanDefinitionValidationException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "eureka.client.enabled", havingValue = "true")
public class EurekaSettingsValidation {
    // Validation before client creation, without printing URLs that could contain credentials.
    @Bean
    public static BeanFactoryPostProcessor verifierAdresseEureka(Environment environnement) {
        return usine -> {
            String adresses = environnement.getProperty("eureka.client.service-url.defaultZone", "");
            try {
                if (adresses.isBlank()) throw new IllegalArgumentException();
                for (String adresse : adresses.split(",", -1)) {
                    URI uri = URI.create(adresse.trim());
                    if (!("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                            || uri.getHost() == null) throw new IllegalArgumentException();
                }
            } catch (IllegalArgumentException exception) {
                throw new BeanDefinitionValidationException(
                        "EUREKA_SERVER_URL doit fournir une URL HTTP(S) valide quand EUREKA_ENABLED=true.");
            }
        };
    }
}

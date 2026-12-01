package tn.pharmaflow.supplier_service.config;

import java.net.URI;
import java.util.Arrays;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.support.BeanDefinitionValidationException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;

@Configuration(proxyBeanMethods = false)
@Profile("config-client")
public class ConfigClientSettingsValidation {
    @Bean
    public static BeanFactoryPostProcessor verifierConfigObligatoire(Environment environnement) {
        return usine -> {
            String[] imports = environnement.getProperty("spring.config.import", String[].class, new String[0]);
            boolean obligatoire = Arrays.stream(imports).anyMatch(i -> i.trim().startsWith("configserver:"));
            try {
                URI uri = URI.create(environnement.getProperty("CONFIG_SERVER_URL", ""));
                if (!environnement.getProperty("spring.cloud.config.enabled", Boolean.class, false)
                        || !obligatoire || uri.getHost() == null
                        || !("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))) {
                    throw new IllegalArgumentException();
                }
            } catch (IllegalArgumentException exception) {
                throw new BeanDefinitionValidationException("Le profil config-client exige un import Config Server non optionnel,"
                        + " un client actif et CONFIG_SERVER_URL HTTP(S) valide.");
            }
        };
    }
}

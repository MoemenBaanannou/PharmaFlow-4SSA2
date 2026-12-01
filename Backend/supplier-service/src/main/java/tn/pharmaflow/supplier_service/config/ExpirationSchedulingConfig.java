package tn.pharmaflow.supplier_service.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import tn.pharmaflow.supplier_service.scheduling.ExpirationReservationsScheduler;
import tn.pharmaflow.supplier_service.service.ReservationOffreService;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "supplier.reservations.expiration", name = "enabled",
        havingValue = "true", matchIfMissing = true)
@EnableScheduling
@EnableConfigurationProperties(ExpirationProperties.class)
public class ExpirationSchedulingConfig {
    @Bean
    public ExpirationReservationsScheduler expirationReservationsScheduler(ReservationOffreService reservations) {
        return new ExpirationReservationsScheduler(reservations);
    }
}

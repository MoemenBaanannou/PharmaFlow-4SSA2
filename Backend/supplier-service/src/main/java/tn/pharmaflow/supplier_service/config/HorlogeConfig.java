package tn.pharmaflow.supplier_service.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class HorlogeConfig {
    @Bean
    public Clock horlogeMetier() {
        return Clock.systemUTC();
    }
}

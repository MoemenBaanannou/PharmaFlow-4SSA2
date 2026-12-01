package tn.pharmaflow.supplier_service.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration(proxyBeanMethods = false)
class HorlogeTestConfig {
    @Bean
    @Primary
    HorlogeMutable horlogeTest() {
        return new HorlogeMutable();
    }

    static class HorlogeMutable extends Clock {
        private final AtomicReference<Instant> instant = new AtomicReference<>();

        HorlogeMutable() {
            reinitialiser();
        }

        void reinitialiser() {
            instant.set(Instant.parse("2026-11-30T12:00:00Z"));
        }

        void avancer(Duration duree) {
            instant.updateAndGet(valeur -> valeur.plus(duree));
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return Clock.fixed(instant(), zone);
        }

        @Override
        public Instant instant() {
            return instant.get();
        }
    }
}

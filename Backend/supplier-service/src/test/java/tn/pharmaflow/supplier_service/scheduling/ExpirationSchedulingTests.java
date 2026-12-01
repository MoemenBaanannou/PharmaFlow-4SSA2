package tn.pharmaflow.supplier_service.scheduling;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.scheduling.TaskScheduler;
import tn.pharmaflow.supplier_service.config.ExpirationSchedulingConfig;
import tn.pharmaflow.supplier_service.exception.ConflitConcurrenceException;
import tn.pharmaflow.supplier_service.service.ReservationOffreService;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ExpirationSchedulingTests {
    @Test
    void enregistreLaTacheAvecLintervalleConfigureEtExecuteLeServiceSansAttendre() {
        ReservationOffreService service = mock(ReservationOffreService.class);
        TaskScheduler horloge = mock(TaskScheduler.class);
        AtomicReference<Runnable> tache = new AtomicReference<>();
        when(horloge.scheduleWithFixedDelay(any(Runnable.class), any(Instant.class), eq(Duration.ofMillis(1234))))
                .thenAnswer(appel -> {
                    tache.set(appel.getArgument(0));
                    return mock(ScheduledFuture.class);
                });
        contexte(service, horloge).withPropertyValues("supplier.reservations.expiration.enabled=true",
                "supplier.reservations.expiration.interval-millis=1234",
                "supplier.reservations.expiration.initial-delay-millis=50").run(application -> {
                    assertNull(application.getStartupFailure());
                    assertNotNull(tache.get(), "Spring doit enregistrer la vraie methode @Scheduled.");
                    tache.get().run();
                    tache.get().run();
                    verify(service, times(2)).traiterReservationsExpirees();
                });
    }

    @Test
    void desactiverLeSchedulerNeCreeNiBeanNiTache() {
        ReservationOffreService service = mock(ReservationOffreService.class);
        TaskScheduler horloge = mock(TaskScheduler.class);
        contexte(service, horloge).withPropertyValues("supplier.reservations.expiration.enabled=false")
                .run(application -> {
                    assertNull(application.getStartupFailure());
                    assertTrue(application.getBeansOfType(ExpirationReservationsScheduler.class).isEmpty());
                    verifyNoInteractions(service, horloge);
                });
    }

    @Test
    void refuseUnIntervalleNulQuandLeSchedulerEstActif() {
        contexte(mock(ReservationOffreService.class), mock(TaskScheduler.class))
                .withPropertyValues("supplier.reservations.expiration.enabled=true",
                        "supplier.reservations.expiration.interval-millis=0")
                .run(application -> assertNotNull(application.getStartupFailure()));
    }

    @Test
    void unConflitEtUneErreurTechniqueNeSupprimentPasLeProchainPassage() {
        ReservationOffreService service = mock(ReservationOffreService.class);
        when(service.traiterReservationsExpirees()).thenThrow(new ConflitConcurrenceException())
                .thenThrow(new IllegalStateException("Erreur simulee")).thenReturn(1);
        var scheduler = new ExpirationReservationsScheduler(service);
        assertDoesNotThrow(scheduler::expirer);
        assertDoesNotThrow(scheduler::expirer);
        assertDoesNotThrow(scheduler::expirer);
        verify(service, times(3)).traiterReservationsExpirees();
    }

    private ApplicationContextRunner contexte(ReservationOffreService service, TaskScheduler horloge) {
        return new ApplicationContextRunner().withUserConfiguration(ExpirationSchedulingConfig.class)
                .withBean(ReservationOffreService.class, () -> service)
                .withBean("taskScheduler", TaskScheduler.class, () -> horloge);
    }
}

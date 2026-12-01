package tn.pharmaflow.supplier_service.scheduling;

import jakarta.persistence.OptimisticLockException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import tn.pharmaflow.supplier_service.exception.ConflitConcurrenceException;
import tn.pharmaflow.supplier_service.service.ReservationOffreService;

public class ExpirationReservationsScheduler {
    private static final Logger LOGGER = LoggerFactory.getLogger(ExpirationReservationsScheduler.class);
    private final ReservationOffreService reservations;

    public ExpirationReservationsScheduler(ReservationOffreService reservations) {
        this.reservations = reservations;
    }

    @Scheduled(fixedDelayString = "${supplier.reservations.expiration.interval-millis:60000}",
            initialDelayString = "${supplier.reservations.expiration.initial-delay-millis:10000}")
    public void expirer() {
        try {
            int nombre = reservations.traiterReservationsExpirees();
            if (nombre > 0) {
                LOGGER.info("Reservations expirees : {}", nombre);
            }
        } catch (ConflitConcurrenceException | ConcurrencyFailureException | OptimisticLockException exception) {
            // La transaction du service est deja annulee : le prochain passage relira les donnees.
            LOGGER.warn("Conflit pendant l'expiration; nouvelle lecture au prochain passage.");
        } catch (RuntimeException exception) {
            LOGGER.error("Expiration echouee ({}); nouvelle tentative au prochain passage.",
                    exception.getClass().getSimpleName());
        }
    }
}

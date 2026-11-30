package tn.esprit.pharmflow.claimsreturnsservice.event;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Services raise events with Spring's ApplicationEventPublisher inside their transaction.
 * They are only sent out AFTER the commit, so a rolled-back change never produces an event.
 */
@Component
@RequiredArgsConstructor
public class ClaimsEventRelay {

    private final EventPublisher eventPublisher;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void relayer(ClaimsEvent event) {
        eventPublisher.publier(EventEnvelope.of(event));
    }
}

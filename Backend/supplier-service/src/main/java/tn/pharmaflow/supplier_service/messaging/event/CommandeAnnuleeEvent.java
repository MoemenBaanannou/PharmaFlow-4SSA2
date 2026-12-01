package tn.pharmaflow.supplier_service.messaging.event;

import java.time.Instant;
import java.util.UUID;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CommandeAnnuleeEvent(@NotNull UUID eventId, @NotNull UUID commandeIdExterne,
        @NotNull Instant dateEvenement, @NotNull @Min(1) @Max(1) Integer schemaVersion) {
}

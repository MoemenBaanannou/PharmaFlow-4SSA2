package tn.pharmaflow.supplier_service.config;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "supplier.reservations.expiration")
public record ExpirationProperties(@DefaultValue("60000") @Min(1) long intervalMillis,
        @DefaultValue("10000") @Min(0) long initialDelayMillis) {
}

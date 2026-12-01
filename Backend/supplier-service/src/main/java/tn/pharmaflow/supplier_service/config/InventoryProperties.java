package tn.pharmaflow.supplier_service.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.AssertTrue;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "inventory")
@Validated
public record InventoryProperties(@DefaultValue("") String url,
        @DefaultValue("false") boolean discoveryEnabled,
        @DefaultValue("1000") @Min(1) int connectTimeoutMillis,
        @DefaultValue("2000") @Min(1) int readTimeoutMillis) {

    @AssertTrue(message = "Choisir une URL Inventory ou la decouverte, pas les deux.")
    public boolean isModeUnique() {
        return url.isBlank() || !discoveryEnabled;
    }
}

package tn.pharmaflow.supplier_service.security;

import java.util.List;
import jakarta.validation.constraints.AssertTrue;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("inventory.oauth2")
public record InventoryOAuthProperties(@DefaultValue("false") boolean enabled,
        @DefaultValue("") String tokenUri, @DefaultValue("") String clientId,
        @DefaultValue("") String clientSecret, @DefaultValue List<String> scopes) {
    @AssertTrue(message = "OAuth Inventory actif exige tokenUri HTTP(S), clientId, secret et scopes non vides.")
    public boolean isConfigurationValide() {
        return !enabled || SupplierSecurityProperties.urlValide(tokenUri) && !clientId.isBlank()
                && !clientSecret.isBlank() && !scopes.isEmpty() && scopes.stream().noneMatch(String::isBlank);
    }
    @Override public String toString() { return "InventoryOAuthProperties[enabled=" + enabled + ", credentials=REDACTED]"; }
}

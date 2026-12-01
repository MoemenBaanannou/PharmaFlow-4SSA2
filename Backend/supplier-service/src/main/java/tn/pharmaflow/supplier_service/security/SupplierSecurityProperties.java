package tn.pharmaflow.supplier_service.security;

import java.net.URI;
import java.util.List;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("supplier.security")
public record SupplierSecurityProperties(@NotBlank String issuerUri, @NotBlank String jwkSetUri,
        @NotBlank String audience, @DefaultValue("") String rolesClientId,
        @DefaultValue("fournisseur_user_id") @NotBlank String fournisseurIdClaim,
        @DefaultValue("FOURNISSEUR") @NotBlank String fournisseurRole,
        @DefaultValue("PHARMACIEN") @NotBlank String pharmacienRole,
        @DefaultValue("ADMINISTRATEUR") @NotBlank String administrateurRole,
        @DefaultValue List<String> orderClientIds, @DefaultValue List<String> emergencyClientIds,
        @DefaultValue List<String> monitoringClientIds, @DefaultValue List<String> corsAllowedOrigins) {

    @AssertTrue(message = "Issuer et JWKS doivent etre des URL HTTP(S) sans credentials, query ou fragment.")
    public boolean isUrlsValides() {
        return urlValide(issuerUri) && urlValide(jwkSetUri);
    }

    public static boolean urlValide(String valeur) {
        try {
            URI uri = URI.create(valeur);
            return uri.getHost() != null && uri.getUserInfo() == null && uri.getQuery() == null
                    && uri.getFragment() == null && ("https".equalsIgnoreCase(uri.getScheme())
                    || "http".equalsIgnoreCase(uri.getScheme()));
        } catch (IllegalArgumentException | NullPointerException exception) { return false; }
    }

    @AssertTrue(message = "Les roles humains doivent etre distincts et les origines CORS explicites.")
    public boolean isContratValide() {
        return !fournisseurRole.equals(pharmacienRole) && !fournisseurRole.equals(administrateurRole)
                && !pharmacienRole.equals(administrateurRole)
                && corsAllowedOrigins.stream().allMatch(o -> urlValide(o) && !o.contains("*")
                        && URI.create(o).getPath().isEmpty());
    }
}

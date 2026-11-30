package tn.esprit.pharmflow.claimsreturnsservice.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tn.esprit.pharmflow.claimsreturnsservice.exception.AccesRefuseException;

import java.util.UUID;

/**
 * Used while Keycloak is not wired (claims.security.enabled=false, always in the local profile):
 * the caller is described by headers X-User-Role, X-User-Id, X-Pharmacie-Id, X-Fournisseur-Id.
 */
@Component
@ConditionalOnProperty(name = "claims.security.enabled", havingValue = "false", matchIfMissing = true)
public class HeaderCurrentUserProvider implements CurrentUserProvider {

    @Override
    public CurrentUser current() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs)) {
            throw new AccesRefuseException("No HTTP request: no current user");
        }
        HttpServletRequest request = attrs.getRequest();
        String role = request.getHeader("X-User-Role");
        if (role == null || role.isBlank()) {
            throw new AccesRefuseException("Header X-User-Role is required while security is disabled");
        }
        String id = request.getHeader("X-User-Id");
        return new CurrentUser(
                id == null ? "local-user" : id,
                Role.valueOf(role.trim().toUpperCase()),
                asUuid(request.getHeader("X-Pharmacie-Id")),
                asUuid(request.getHeader("X-Fournisseur-Id")));
    }

    private UUID asUuid(String header) {
        return header == null || header.isBlank() ? null : UUID.fromString(header.trim());
    }
}

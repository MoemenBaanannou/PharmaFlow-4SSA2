package tn.esprit.pharmflow.claimsreturnsservice.security;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import tn.esprit.pharmflow.claimsreturnsservice.config.ClaimsProperties;
import tn.esprit.pharmflow.claimsreturnsservice.exception.AccesRefuseException;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Reads the caller from the Keycloak JWT: roles in realm_access.roles, ids in configurable claims. */
@Component
@ConditionalOnProperty(name = "claims.security.enabled", havingValue = "true")
@RequiredArgsConstructor
public class JwtCurrentUserProvider implements CurrentUserProvider {

    private final ClaimsProperties properties;

    @Override
    public CurrentUser current() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (!(auth instanceof JwtAuthenticationToken token)) {
            throw new AccesRefuseException("No authenticated user");
        }
        Jwt jwt = token.getToken();
        return new CurrentUser(
                jwt.getSubject(),
                role(jwt),
                asUuid(jwt.getClaim(properties.security().pharmacieIdClaim())),
                asUuid(jwt.getClaim(properties.security().fournisseurIdClaim())));
    }

    /** Most privileged role wins if a user has several. */
    private Role role(Jwt jwt) {
        List<String> roles = realmRoles(jwt);
        for (Role role : List.of(Role.ADMIN, Role.FOURNISSEUR, Role.PHARMACIEN)) {
            if (roles.contains(role.name())) {
                return role;
            }
        }
        throw new AccesRefuseException("No PharmaFlow role in token");
    }

    @SuppressWarnings("unchecked")
    public static List<String> realmRoles(Jwt jwt) {
        Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
        if (realmAccess == null || !(realmAccess.get("roles") instanceof Collection<?> roles)) {
            return List.of();
        }
        return ((Collection<Object>) roles).stream().map(String::valueOf).toList();
    }

    private UUID asUuid(Object claim) {
        return claim == null ? null : UUID.fromString(String.valueOf(claim));
    }
}

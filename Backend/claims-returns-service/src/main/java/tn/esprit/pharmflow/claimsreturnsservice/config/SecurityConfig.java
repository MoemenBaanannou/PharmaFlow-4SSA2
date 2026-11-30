package tn.esprit.pharmflow.claimsreturnsservice.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import tn.esprit.pharmflow.claimsreturnsservice.security.JwtCurrentUserProvider;

/**
 * Keycloak is not wired in PharmaFlow yet, so security sits behind claims.security.enabled.
 * Either way, fine-grained checks (own pharmacy / own supplier) are done in the services via AccessGuard.
 */
@Configuration
@ConditionalOnWebApplication
public class SecurityConfig {

    /** claims.security.enabled=true: OAuth2 resource server validating Keycloak JWTs. */
    @Bean
    @ConditionalOnProperty(name = "claims.security.enabled", havingValue = "true")
    public SecurityFilterChain keycloakFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health/**", "/actuator/info").permitAll()
                        .requestMatchers("/api/**").hasAnyRole("PHARMACIEN", "FOURNISSEUR", "ADMIN")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth -> oauth.jwt(jwt -> jwt.jwtAuthenticationConverter(keycloakConverter())))
                .build();
    }

    /** claims.security.enabled=false (default, local profile): open API, caller given by X-User-* headers. */
    @Bean
    @ConditionalOnProperty(name = "claims.security.enabled", havingValue = "false", matchIfMissing = true)
    public SecurityFilterChain openFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .build();
    }

    /** Maps Keycloak realm_access.roles to ROLE_* authorities. */
    private JwtAuthenticationConverter keycloakConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> JwtCurrentUserProvider.realmRoles(jwt).stream()
                .map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role))
                .toList());
        return converter;
    }
}

package tn.pharmaflow.supplier_service.security;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import tools.jackson.databind.json.JsonMapper;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(SupplierSecurityProperties.class)
public class SupplierSecurityConfig {
    @Bean public JwtDecoder supplierJwtDecoder(SupplierSecurityProperties proprietes, Environment environnement) {
        if (environnement.acceptsProfiles(Profiles.of("prod"))
                && (!proprietes.issuerUri().startsWith("https://") || !proprietes.jwkSetUri().startsWith("https://"))) {
            throw new IllegalStateException("Le profil prod exige HTTPS pour issuer et JWKS.");
        }
        var fabrique = new SimpleClientHttpRequestFactory();
        fabrique.setConnectTimeout(Duration.ofSeconds(2));
        fabrique.setReadTimeout(Duration.ofSeconds(2));
        NimbusJwtDecoder decodeur = NimbusJwtDecoder.withJwkSetUri(proprietes.jwkSetUri())
                .restOperations(new RestTemplate(fabrique)).build();
        OAuth2TokenValidator<Jwt> contrat = jwt -> {
            boolean valide = jwt.getExpiresAt() != null && jwt.getSubject() != null && !jwt.getSubject().isBlank()
                    && jwt.getAudience() != null && jwt.getAudience().contains(proprietes.audience());
            return valide ? OAuth2TokenValidatorResult.success() : OAuth2TokenValidatorResult.failure(
                    new OAuth2Error("invalid_token", "Contrat JWT invalide.", null));
        };
        decodeur.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(proprietes.issuerUri()), contrat));
        return new SupplierJwtDecoder(decodeur);
    }

    @Bean public SecurityFilterChain supplierSecurityFilterChain(HttpSecurity http,
            SupplierSecurityProperties proprietes, JsonMapper json, Clock horloge) throws Exception {
        var erreurs = new SecurityErrorHandler(json, horloge);
        return http.csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(cors(proprietes)))
                .sessionManagement(sessions -> sessions.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .requestCache(AbstractHttpConfigurer::disable).formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable).logout(AbstractHttpConfigurer::disable)
                .exceptionHandling(e -> e.authenticationEntryPoint(erreurs).accessDeniedHandler(erreurs))
                .oauth2ResourceServer(oauth -> oauth.authenticationEntryPoint(erreurs).accessDeniedHandler(erreurs)
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(new KeycloakAuthoritiesConverter(proprietes))))
                .authorizeHttpRequests(regles -> regles
                        .requestMatchers(HttpMethod.GET, "/actuator/health").permitAll()
                        .requestMatchers("/actuator/**", "/openapi.json").hasAuthority("MONITORING_READ")
                        .requestMatchers(HttpMethod.POST, "/api/offres/*/reservations").hasAuthority("RESERVATIONS_WRITE")
                        .requestMatchers(HttpMethod.GET, "/api/offres", "/api/offres/*", "/api/offres/fournisseur/*",
                                "/api/offres/medicament/*", "/api/offres/*/disponibilite").hasAuthority("OFFRES_READ")
                        .requestMatchers(HttpMethod.POST, "/api/offres").hasAuthority("OFFRES_WRITE")
                        .requestMatchers(HttpMethod.PUT, "/api/offres/*").hasAuthority("OFFRES_WRITE")
                        .requestMatchers(HttpMethod.PATCH, "/api/offres/*/activation", "/api/offres/*/desactivation").hasAuthority("OFFRES_WRITE")
                        .requestMatchers(HttpMethod.DELETE, "/api/offres/*").hasAuthority("OFFRES_WRITE")
                        .requestMatchers(HttpMethod.GET, "/api/reservations", "/api/reservations/*",
                                "/api/reservations/commande/*", "/api/reservations/offre/*").hasAuthority("RESERVATIONS_READ")
                        .requestMatchers(HttpMethod.POST, "/api/reservations", "/api/reservations/*/confirmation",
                                "/api/reservations/*/liberation", "/api/reservations/*/liberer").hasAuthority("RESERVATIONS_WRITE")
                        .requestMatchers(HttpMethod.PUT, "/api/reservations/*").hasAuthority("RESERVATIONS_WRITE")
                        .requestMatchers(HttpMethod.DELETE, "/api/reservations/*").hasAuthority("RESERVATIONS_WRITE")
                        .anyRequest().denyAll()).build();
    }

    private UrlBasedCorsConfigurationSource cors(SupplierSecurityProperties proprietes) {
        var configuration = new CorsConfiguration();
        configuration.setAllowedOrigins(proprietes.corsAllowedOrigins());
        configuration.setAllowedMethods(List.of("GET", "HEAD", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept", "If-Match"));
        configuration.setExposedHeaders(List.of("ETag", "Location"));
        configuration.setAllowCredentials(false);
        var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", configuration);
        return source;
    }
}

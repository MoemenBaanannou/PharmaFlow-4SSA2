package tn.esprit.pharmflow.userservice;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

@Configuration
class UserSecurity {

    @Bean
    SecurityContextRepository adminSessions() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    SecurityFilterChain userEndpoints(HttpSecurity http, SecurityContextRepository adminSessions) throws Exception {
        var paths = PathPatternRequestMatcher.withDefaults();
        var register = paths.matcher(HttpMethod.POST, WorkspaceAccessController.WORKSPACE_PATH + "/register");
        var login = paths.matcher(HttpMethod.POST, WorkspaceAccessController.WORKSPACE_PATH + "/login");
        var session = paths.matcher(WorkspaceAccessController.WORKSPACE_PATH + "/session");
        var adminLogin = paths.matcher(HttpMethod.POST, "/api/users/session");

        return http.csrf(csrf -> csrf.ignoringRequestMatchers(register, login)
                        .ignoringRequestMatchers(request -> {
                            String header = request.getHeader(HttpHeaders.AUTHORIZATION);
                            return adminLogin.matches(request) && header != null
                                    && header.regionMatches(true, 0, "Basic ", 0, 6);
                        }))
                .requestCache(AbstractHttpConfigurer::disable)
                .securityContext(context -> context.securityContextRepository(adminSessions))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(register, login, session).permitAll()
                        .requestMatchers("/api/users", "/api/users/**").hasRole("ADMIN")
                        .anyRequest().denyAll())
                .httpBasic(Customizer.withDefaults())
                .build();
    }
}

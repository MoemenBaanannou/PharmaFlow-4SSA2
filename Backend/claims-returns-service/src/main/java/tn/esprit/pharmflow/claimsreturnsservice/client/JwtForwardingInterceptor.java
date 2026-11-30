package tn.esprit.pharmflow.claimsreturnsservice.client;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Forwards the caller's JWT to the downstream service so it can apply its own authorization.
 * Calls made by schedulers have no caller: no header is added.
 */
@Component
public class JwtForwardingInterceptor implements RequestInterceptor {

    @Override
    public void apply(RequestTemplate template) {
        String header = bearerFromSecurityContext();
        if (header == null) {
            header = authorizationFromIncomingRequest();
        }
        if (header != null) {
            template.header(HttpHeaders.AUTHORIZATION, header);
        }
    }

    private String bearerFromSecurityContext() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwt) {
            return "Bearer " + jwt.getToken().getTokenValue();
        }
        return null;
    }

    private String authorizationFromIncomingRequest() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            return attrs.getRequest().getHeader(HttpHeaders.AUTHORIZATION);
        }
        return null;
    }
}

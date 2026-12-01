package tn.pharmaflow.supplier_service.security;

import java.io.IOException;
import java.time.Clock;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import tools.jackson.databind.json.JsonMapper;
import tn.pharmaflow.supplier_service.dto.erreur.ApiErrorDTO;

public final class SecurityErrorHandler implements AuthenticationEntryPoint, AccessDeniedHandler {
    private final JsonMapper json;
    private final Clock horloge;
    public SecurityErrorHandler(JsonMapper json, Clock horloge) { this.json = json; this.horloge = horloge; }

    @Override public void commence(HttpServletRequest requete, HttpServletResponse reponse,
            AuthenticationException exception) throws IOException {
        reponse.setHeader("WWW-Authenticate", "Bearer");
        ecrire(requete, reponse, HttpStatus.UNAUTHORIZED, "Un JWT Bearer valide est requis.");
    }
    @Override public void handle(HttpServletRequest requete, HttpServletResponse reponse,
            AccessDeniedException exception) throws IOException {
        ecrire(requete, reponse, HttpStatus.FORBIDDEN, "Permissions insuffisantes pour cette operation.");
    }
    private void ecrire(HttpServletRequest requete, HttpServletResponse reponse, HttpStatus statut,
            String message) throws IOException {
        reponse.setStatus(statut.value());
        reponse.setContentType(MediaType.APPLICATION_JSON_VALUE);
        reponse.setCharacterEncoding("UTF-8");
        reponse.getWriter().write(json.writeValueAsString(new ApiErrorDTO(horloge.instant(), statut.value(),
                statut.getReasonPhrase(), message, requete.getRequestURI())));
    }
}

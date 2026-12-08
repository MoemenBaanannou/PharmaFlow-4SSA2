package tn.esprit.pharmflow.userservice;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users/session")
class AdminSessionController {

    private final SecurityContextRepository sessions;

    AdminSessionController(SecurityContextRepository sessions) {
        this.sessions = sessions;
    }

    @PostMapping
    SessionView signIn(Authentication authentication, CsrfToken csrf, HttpServletRequest request,
            HttpServletResponse response) {
        if (request.getSession(false) != null) request.changeSessionId();
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        sessions.saveContext(context, request, response);
        return session(authentication, csrf);
    }

    @GetMapping
    SessionView session(Authentication authentication, CsrfToken csrf) {
        return new SessionView(authentication.getName(), csrf.getToken());
    }

    @DeleteMapping
    ResponseEntity<Void> signOut(Authentication authentication, HttpServletRequest request, HttpServletResponse response) {
        new SecurityContextLogoutHandler().logout(request, response, authentication);
        return ResponseEntity.noContent().build();
    }

    record SessionView(String username, String csrfToken) {}
}

package tn.esprit.pharmflow.userservice;

import java.net.URI;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import tn.esprit.pharmflow.userservice.UtilisateurController.UserResponse;

@RestController
@RequestMapping(WorkspaceAccessController.WORKSPACE_PATH)
class WorkspaceAccessController {

    static final String WORKSPACE_PATH = "/api/users/{workspace:pharmacists|suppliers|logistics}";

    private final UtilisateurService users;

    WorkspaceAccessController(UtilisateurService users) {
        this.users = users;
    }

    @PostMapping("/register")
    ResponseEntity<UserResponse> register(@PathVariable String workspace, @Valid @RequestBody Registration request,
            HttpServletRequest http) {
        var user = users.registerWorkspaceUser(role(workspace), request);
        if (user.statut() == StatutUtilisateur.ACTIF) start(http, user);
        return ResponseEntity.created(URI.create("/api/users/" + user.id())).body(user);
    }

    @PostMapping("/login")
    UserResponse login(@PathVariable String workspace, @Valid @RequestBody Login request, HttpServletRequest http) {
        var user = users.signInWorkspaceUser(role(workspace), request.email(), request.password());
        start(http, user);
        return user;
    }

    @GetMapping("/session")
    SessionView restore(@PathVariable String workspace, HttpServletRequest request, CsrfToken csrf) {
        var role = role(workspace);
        var session = request.getSession(false);
        if (session == null || !(session.getAttribute(sessionKey(role)) instanceof Long id)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        }
        var user = users.getActiveWorkspaceUser(id, role);
        return new SessionView(user.id(), user.nom(), user.email(), user.pharmacieId(), csrf.getToken());
    }

    @DeleteMapping("/session")
    ResponseEntity<Void> logout(@PathVariable String workspace, HttpServletRequest request) {
        var session = request.getSession(false);
        if (session != null) session.removeAttribute(sessionKey(role(workspace)));
        return ResponseEntity.noContent().build();
    }

    private static void start(HttpServletRequest request, UserResponse user) {
        if (request.getSession(false) != null) request.changeSessionId();
        request.getSession().setAttribute(sessionKey(user.role()), user.id());
    }

    private static String sessionKey(RoleUtilisateur role) {
        return WorkspaceAccessController.class.getName() + ".userId." + role.name();
    }

    private static RoleUtilisateur role(String workspace) {
        return switch (workspace) {
            case "pharmacists" -> RoleUtilisateur.PHARMACIEN;
            case "suppliers" -> RoleUtilisateur.FOURNISSEUR;
            case "logistics" -> RoleUtilisateur.LOGISTIQUE;
            default -> throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        };
    }

    record Registration(@NotBlank @Size(max = 100) String nom, @NotBlank @Email @Size(max = 254) String email,
            @Pattern(regexp = "el-manar|ariana|les-jasmins") String pharmacieId,
            @NotBlank @Size(min = 8, max = 128) String password) {}

    record Login(@NotBlank @Email @Size(max = 254) String email,
            @NotBlank @Size(max = 128) String password) {}

    record SessionView(long id, String nom, String email, String pharmacieId, String csrfToken) {}
}

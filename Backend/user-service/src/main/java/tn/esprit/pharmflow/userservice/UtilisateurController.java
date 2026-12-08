package tn.esprit.pharmflow.userservice;

import java.net.URI;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UtilisateurController {

    private final UtilisateurService service;

    public UtilisateurController(UtilisateurService service) {
        this.service = service;
    }

    @GetMapping
    public List<UserResponse> list(@RequestParam(required = false) RoleUtilisateur role,
            @RequestParam(required = false) StatutUtilisateur statut) {
        return service.list(role, statut);
    }

    @GetMapping("/{id}")
    public UserResponse get(@PathVariable long id) {
        return service.get(id);
    }

    @PostMapping
    public ResponseEntity<UserResponse> create(@Valid @RequestBody UserRequest request) {
        UserResponse user = service.create(request);
        return ResponseEntity.created(URI.create("/api/users/" + user.id())).body(user);
    }

    @PutMapping("/{id}")
    public UserResponse update(@PathVariable long id, @Valid @RequestBody UserRequest request) {
        return service.update(id, request);
    }

    @PatchMapping("/{id}/status")
    public UserResponse changeStatus(@PathVariable long id, @Valid @RequestBody StatusRequest request) {
        return service.changeStatus(id, request.statut());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable long id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    public record UserRequest(
            @NotBlank @Size(max = 100) String nom,
            @NotBlank @Email @Size(max = 254) String email,
            @NotNull RoleUtilisateur role,
            StatutUtilisateur statut,
            @Pattern(regexp = "el-manar|ariana|les-jasmins") String pharmacieId,
            @Size(min = 8, max = 128) String password) {
    }

    public record StatusRequest(@NotNull StatutUtilisateur statut) {
    }

    public record UserResponse(long id, String nom, String email, RoleUtilisateur role, StatutUtilisateur statut, String pharmacieId) {
        static UserResponse from(Utilisateur user) {
            return new UserResponse(user.getId(), user.getNom(), user.getEmail(), user.getRole(), user.getStatut(), user.getPharmacieId());
        }
    }
}

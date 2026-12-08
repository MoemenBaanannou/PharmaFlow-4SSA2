package tn.esprit.pharmflow.userservice;

import java.util.List;
import java.util.Locale;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.Pbkdf2PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import tn.esprit.pharmflow.userservice.UtilisateurController.UserRequest;
import tn.esprit.pharmflow.userservice.UtilisateurController.UserResponse;
import tn.esprit.pharmflow.userservice.messaging.UtilisateurDesactive;
import tn.esprit.pharmflow.userservice.messaging.UtilisateurDesactiveRepository;

@Service
public class UtilisateurService {

    private final Pbkdf2PasswordEncoder passwords = Pbkdf2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    private final String dummyHash = passwords.encode(java.util.UUID.randomUUID().toString());
    private final UtilisateurRepository users;
    private final UtilisateurDesactiveRepository outbox;

    public UtilisateurService(UtilisateurRepository users, UtilisateurDesactiveRepository outbox) {
        this.users = users;
        this.outbox = outbox;
    }

    @Transactional(readOnly = true)
    public List<UserResponse> list(RoleUtilisateur role, StatutUtilisateur statut) {
        Specification<Utilisateur> filters = (root, query, cb) -> cb.isFalse(root.get("supprime"));
        if (role != null) filters = filters.and((root, query, cb) -> cb.equal(root.get("role"), role));
        if (statut != null) filters = filters.and((root, query, cb) -> cb.equal(root.get("statut"), statut));
        return users.findAll(filters, Sort.by("id")).stream().map(UserResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public UserResponse get(long id) {
        return users.findByIdAndSupprimeFalse(id).map(UserResponse::from).orElseThrow(this::notFound);
    }

    @Transactional
    public UserResponse create(UserRequest request) {
        StatutUtilisateur statut = request.statut() == null ? StatutUtilisateur.INVITE : request.statut();
        var user = new Utilisateur(request.nom().strip(), normalizeEmail(request.email()), request.role(), statut);
        updateWorkspaceCredentials(user, request);
        return save(user);
    }

    @Transactional
    public UserResponse update(long id, UserRequest request) {
        Utilisateur user = users.findForUpdate(id).orElseThrow(this::notFound);
        StatutUtilisateur statut = request.statut() == null ? user.getStatut() : request.statut();
        StatutUtilisateur previous = user.getStatut();
        user.update(request.nom().strip(), normalizeEmail(request.email()), request.role(), statut);
        updateWorkspaceCredentials(user, request);
        enqueueDeactivation(user, previous);
        return save(user);
    }

    @Transactional
    public UserResponse changeStatus(long id, StatutUtilisateur statut) {
        Utilisateur user = users.findForUpdate(id).orElseThrow(this::notFound);
        StatutUtilisateur previous = user.getStatut();
        user.changeStatus(statut);
        enqueueDeactivation(user, previous);
        return UserResponse.from(user);
    }

    @Transactional
    public void delete(long id) {
        Utilisateur user = users.findForUpdate(id).orElseThrow(this::notFound);
        StatutUtilisateur previous = user.getStatut();
        user.delete();
        enqueueDeactivation(user, previous);
    }

    @Transactional
    public UserResponse registerWorkspaceUser(RoleUtilisateur role, WorkspaceAccessController.Registration request) {
        boolean pharmacist = role == RoleUtilisateur.PHARMACIEN;
        if (pharmacist != (request.pharmacieId() != null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rattachement pharmacie invalide.");
        }

        StatutUtilisateur status = role == RoleUtilisateur.LOGISTIQUE ? StatutUtilisateur.INVITE : StatutUtilisateur.ACTIF;
        var user = new Utilisateur(request.nom().strip(), normalizeEmail(request.email()), role, status);
        user.setPharmacieId(request.pharmacieId());
        user.setPasswordHash(passwords.encode(request.password()));
        return save(user);
    }

    @Transactional(readOnly = true)
    public UserResponse signInWorkspaceUser(RoleUtilisateur role, String email, String password) {
        var user = users.findByEmailAndSupprimeFalse(normalizeEmail(email)).orElse(null);
        String hash = user == null || user.getPasswordHash() == null ? dummyHash : user.getPasswordHash();
        if (!passwords.matches(password, hash) || user == null || user.getPasswordHash() == null
                || user.getRole() != role || user.getStatut() != StatutUtilisateur.ACTIF) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Adresse ou mot de passe incorrect.");
        }
        return UserResponse.from(user);
    }

    @Transactional(readOnly = true)
    public UserResponse getActiveWorkspaceUser(long id, RoleUtilisateur role) {
        return users.findByIdAndSupprimeFalse(id)
                .filter(user -> user.getRole() == role && user.getStatut() == StatutUtilisateur.ACTIF)
                .map(UserResponse::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    private void updateWorkspaceCredentials(Utilisateur user, UserRequest request) {
        if (request.pharmacieId() != null) user.setPharmacieId(request.pharmacieId());
        if (user.getRole() != RoleUtilisateur.PHARMACIEN) user.setPharmacieId(null);
        if (request.password() != null) user.setPasswordHash(passwords.encode(request.password()));
    }

    private void enqueueDeactivation(Utilisateur user, StatutUtilisateur previous) {
        if (previous != StatutUtilisateur.INACTIF && user.getStatut() == StatutUtilisateur.INACTIF) {
            outbox.save(new UtilisateurDesactive(user.getId()));
        }
    }

    private UserResponse save(Utilisateur user) {
        try {
            return UserResponse.from(users.saveAndFlush(user));
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cette adresse e-mail est déjà utilisée.", ex);
        }
    }

    private static String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    private ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Utilisateur introuvable.");
    }
}

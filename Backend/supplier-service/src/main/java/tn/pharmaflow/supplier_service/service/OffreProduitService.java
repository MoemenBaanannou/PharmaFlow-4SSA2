package tn.pharmaflow.supplier_service.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Consumer;

import jakarta.validation.Validator;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import tn.pharmaflow.supplier_service.entity.OffreProduit;
import tn.pharmaflow.supplier_service.exception.BusinessException;
import tn.pharmaflow.supplier_service.exception.ConflitConcurrenceException;
import tn.pharmaflow.supplier_service.exception.ResourceNotFoundException;
import tn.pharmaflow.supplier_service.repository.OffreProduitRepository;
import tn.pharmaflow.supplier_service.repository.ReservationOffreRepository;
import tn.pharmaflow.supplier_service.messaging.outbox.OffreEvenements;

@Service
@Transactional(readOnly = true)
public class OffreProduitService {
    private final OffreProduitRepository offres;
    private final ReservationOffreRepository reservations;
    private final Validator validator;
    private final InventoryVerificationService inventory;
    private final TransactionTemplate ecritures;
    private final OffreEvenements evenements;

    public OffreProduitService(OffreProduitRepository offres,
            ReservationOffreRepository reservations, Validator validator,
            InventoryVerificationService inventory, PlatformTransactionManager transactions, OffreEvenements evenements) {
        this.offres = offres;
        this.reservations = reservations;
        this.validator = validator;
        this.inventory = inventory;
        this.evenements = evenements;
        this.ecritures = new TransactionTemplate(transactions);
        this.ecritures.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Transactional(propagation = Propagation.NEVER)
    public OffreProduit creerOffre(Long medicamentIdExterne, UUID fournisseurUserId,
            BigDecimal prixUnitaire, String devise, Integer quantiteDisponible) {
        OffreProduit offre = new OffreProduit(medicamentIdExterne, fournisseurUserId,
                prixUnitaire, devise, quantiteDisponible);
        ValidationMetier.verifier(validator, offre);
        inventory.verifierMedicament(medicamentIdExterne);
        return ConcurrenceMetier.executer(() -> ecritures.execute(statut -> offres.saveAndFlush(offre)));
    }

    public OffreProduit consulterOffre(UUID id) {
        ValidationMetier.requis(id, "id");
        return offres.findById(id).orElseThrow(() -> new ResourceNotFoundException("Offre", id));
    }

    public List<OffreProduit> listerOffres() {
        return offres.findAll();
    }

    public List<OffreProduit> listerOffresFournisseur(UUID fournisseurUserId) {
        return offres.findByFournisseurUserId(ValidationMetier.requis(fournisseurUserId, "fournisseurUserId"));
    }

    public List<OffreProduit> listerOffresActives() {
        return offres.findByActiveTrue();
    }

    public List<OffreProduit> rechercherParMedicament(Long medicamentIdExterne) {
        return offres.findByMedicamentIdExterne(ValidationMetier.requis(medicamentIdExterne, "medicamentIdExterne"));
    }

    public boolean estDisponible(UUID id, Integer quantiteDemandee) {
        if (quantiteDemandee == null || quantiteDemandee <= 0) {
            throw new BusinessException("DONNEES_INVALIDES", "La quantite demandee doit etre strictement positive.");
        }
        OffreProduit offre = consulterOffre(id);
        return Boolean.TRUE.equals(offre.getActive()) && offre.getQuantiteDisponible() >= quantiteDemandee;
    }

    @Transactional
    public OffreProduit modifierPrix(UUID id, UUID fournisseurUserId, Long version, BigDecimal prix) {
        return modifier(id, fournisseurUserId, version, offre -> offre.setPrixUnitaire(prix));
    }

    @Transactional
    public OffreProduit modifierDevise(UUID id, UUID fournisseurUserId, Long version, String devise) {
        return modifier(id, fournisseurUserId, version, offre -> appliquerDevise(offre, devise));
    }

    @Transactional
    public OffreProduit modifierOffre(UUID id, UUID fournisseurUserId, Long version,
            BigDecimal prix, String devise, Integer quantite) {
        return modifier(id, fournisseurUserId, version, offre -> {
            offre.setPrixUnitaire(prix);
            appliquerDevise(offre, devise);
            offre.setQuantiteDisponible(quantite);
        });
    }

    private void appliquerDevise(OffreProduit offre, String devise) {
        if (!Objects.equals(offre.getDevise(), devise) && reservations.existsByOffre_Id(offre.getId())) {
            throw new BusinessException("DEVISE_FIGEE", "La devise est figee apres la premiere reservation.");
        }
        offre.setDevise(devise);
    }

    @Transactional
    public OffreProduit modifierQuantiteDisponible(UUID id, UUID fournisseurUserId, Long version, Integer quantite) {
        return modifier(id, fournisseurUserId, version, offre -> offre.setQuantiteDisponible(quantite));
    }

    @Transactional(propagation = Propagation.NEVER)
    public OffreProduit activerOffre(UUID id, UUID fournisseurUserId, Long version) {
        OffreProduit photographie = offreModifiable(id, fournisseurUserId, version);
        inventory.verifierMedicament(photographie.getMedicamentIdExterne());
        return ConcurrenceMetier.executer(() -> ecritures.execute(statut ->
                modifier(id, fournisseurUserId, version, offre -> offre.setActive(true))));
    }

    @Transactional
    public OffreProduit desactiverOffre(UUID id, UUID fournisseurUserId, Long version) {
        return modifier(id, fournisseurUserId, version, offre -> offre.setActive(false));
    }

    @Transactional
    public void supprimerOffre(UUID id, UUID fournisseurUserId, Long version) {
        OffreProduit offre = offreModifiable(id, fournisseurUserId, version);
        if (reservations.existsByOffre_Id(id)) {
            throw new BusinessException("HISTORIQUE_RESERVATIONS", "Desactiver cette offre pour conserver ses reservations.");
        }
        try {
            ConcurrenceMetier.executer(() -> {
                offres.delete(offre);
                offres.flush();
                return null;
            });
        } catch (DataIntegrityViolationException exception) {
            throw new BusinessException("HISTORIQUE_RESERVATIONS", "Une reservation empeche la suppression.", exception);
        }
    }

    private OffreProduit modifier(UUID id, UUID fournisseurUserId, Long version, Consumer<OffreProduit> changement) {
        OffreProduit offre = offreModifiable(id, fournisseurUserId, version);
        var avant = OffreEvenements.EtatOffre.lire(offre);
        changement.accept(offre);
        ValidationMetier.verifier(validator, offre);
        return ConcurrenceMetier.executer(() -> {
            OffreProduit resultat = offres.saveAndFlush(offre);
            evenements.enregistrerDifferences(resultat, avant);
            return resultat;
        });
    }

    private OffreProduit offreModifiable(UUID id, UUID fournisseurUserId, Long version) {
        ValidationMetier.requis(fournisseurUserId, "fournisseurUserId");
        ValidationMetier.requis(version, "version");
        OffreProduit offre = consulterOffre(id);
        if (!offre.getFournisseurUserId().equals(fournisseurUserId)) {
            throw new BusinessException("ACCES_INTERDIT", "Cette offre appartient a un autre fournisseur.");
        }
        if (!offre.getVersion().equals(version)) {
            throw new ConflitConcurrenceException();
        }
        return offre;
    }
}

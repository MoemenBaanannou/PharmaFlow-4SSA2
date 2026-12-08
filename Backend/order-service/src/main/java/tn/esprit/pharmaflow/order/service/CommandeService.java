package tn.esprit.pharmaflow.order.service;

import feign.FeignException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.pharmaflow.order.client.SupplierClient;
import tn.esprit.pharmaflow.order.entity.Commande;
import tn.esprit.pharmaflow.order.entity.LigneCommande;
import tn.esprit.pharmaflow.order.event.CommandeConfirmeeEvent;
import tn.esprit.pharmaflow.order.messaging.OrderRabbitService;
import tn.esprit.pharmaflow.order.repository.CommandeRepository;
import tn.esprit.pharmaflow.order.repository.LigneCommandeRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.List;

@Service
@Transactional
public class CommandeService {

    private final CommandeRepository commandeRepository;
    private final LigneCommandeRepository ligneCommandeRepository;
    private final SupplierClient supplierClient;
    private final OrderRabbitService orderRabbitService;

    public CommandeService(CommandeRepository commandeRepository,
                           LigneCommandeRepository ligneCommandeRepository,
                           SupplierClient supplierClient,
                           OrderRabbitService orderRabbitService) {
        this.commandeRepository = commandeRepository;
        this.ligneCommandeRepository = ligneCommandeRepository;
        this.supplierClient = supplierClient;
        this.orderRabbitService = orderRabbitService;
    }

    public Commande creerCommande(Commande commande) {
        if (commande.getLignes() != null) {
            List<LigneCommande> lignesCopies = List.copyOf(commande.getLignes());
            commande.getLignes().clear();
            for (LigneCommande ligne : lignesCopies) {
                commande.addLigne(ligne);
            }
        }
        commande.recalculerMontantTotal();
        return commandeRepository.save(commande);
    }

    public long creerDepuisProposition(Long urgenceId, Long propositionId, Long pharmacieUserId,
                                      Long offreId, Integer quantite, BigDecimal prixUnitaire) {
        var existing = findUrgentOrder(urgenceId, propositionId, pharmacieUserId);
        if (existing.isPresent()) return existing.get();

        var commande = new Commande();
        commande.setPharmacieUserId(pharmacieUserId);
        commande.lierPropositionUrgente(urgenceId, propositionId);
        commande.setStatut("URGENTE");
        commande.addLigne(new LigneCommande(offreId, quantite, prixUnitaire));
        return creerCommande(commande).getId();
    }

    @Transactional(readOnly = true)
    public Optional<Long> findUrgentOrder(Long urgenceId, Long propositionId, Long pharmacieUserId) {
        return commandeRepository.findByUrgenceAcceptationId(urgenceId).map(existing -> {
            if (!propositionId.equals(existing.getPropositionUrgenteId())
                    || !pharmacieUserId.equals(existing.getPharmacieUserId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "A different proposal already created this order");
            }
            return existing.getId();
        });
    }

    @Transactional(readOnly = true)
    public List<Commande> getAllCommandes() {
        return commandeRepository.findAll();
    }

    @Transactional(readOnly = true)
    public Commande getCommandeById(Long id) {
        return commandeRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Commande introuvable avec l'id : " + id));
    }

    public Commande updateStatut(Long id, String nouveauStatut) {
        Commande commande = getCommandeById(id);
        commande.setStatut(nouveauStatut);
        return commandeRepository.save(commande);
    }

    public Commande confirmerCommande(Long id) {
        Commande commande = getCommandeById(id);

        if (commande.getLignes() != null) {
            for (LigneCommande ligne : commande.getLignes()) {
                try {
                    ResponseEntity<Void> response = supplierClient.reserverQuantite(
                            ligne.getOffreId(),
                            ligne.getQuantite()
                    );
                    if (!response.getStatusCode().is2xxSuccessful()) {
                        throw new IllegalStateException(
                                "Échec de réservation chez Supplier Service pour l'offre " + ligne.getOffreId()
                        );
                    }
                } catch (FeignException ex) {
                    throw new IllegalStateException(
                            "Erreur appel Supplier Service (status " + ex.status()
                                    + ") pour l'offre " + ligne.getOffreId(), ex
                    );
                }
            }
        }

        commande.setStatut("CONFIRMEE");
        Commande savedCommande = commandeRepository.save(commande);

        CommandeConfirmeeEvent event = new CommandeConfirmeeEvent(
                savedCommande.getId(),
                savedCommande.getPharmacieUserId(),
                savedCommande.getMontantTotal(),
                LocalDateTime.now()
        );
        orderRabbitService.publierCommandeConfirmee(event);

        return savedCommande;
    }

    public void deleteCommande(Long id) {
        if (!commandeRepository.existsById(id)) {
            throw new RuntimeException("Commande introuvable avec l'id : " + id);
        }
        commandeRepository.deleteById(id);
    }

    public Commande ajouterLigne(Long commandeId, LigneCommande ligne) {
        Commande commande = getCommandeById(commandeId);
        commande.addLigne(ligne);
        return commandeRepository.save(commande);
    }

    public Commande modifierLigne(Long commandeId, Long ligneId, LigneCommande ligneMaj) {
        Commande commande = getCommandeById(commandeId);
        LigneCommande ligne = commande.getLignes().stream()
                .filter(l -> l.getId() != null && l.getId().equals(ligneId))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("LigneCommande introuvable avec l'id : " + ligneId));

        ligne.setOffreId(ligneMaj.getOffreId());
        ligne.setQuantite(ligneMaj.getQuantite());
        ligne.setPrixUnitaire(ligneMaj.getPrixUnitaire());

        commande.recalculerMontantTotal();
        return commandeRepository.save(commande);
    }

    public Commande supprimerLigne(Long commandeId, Long ligneId) {
        Commande commande = getCommandeById(commandeId);
        LigneCommande ligne = commande.getLignes().stream()
                .filter(l -> l.getId() != null && l.getId().equals(ligneId))
                .findFirst()
                .orElseThrow(() -> new RuntimeException("LigneCommande introuvable avec l'id : " + ligneId));

        commande.removeLigne(ligne);
        return commandeRepository.save(commande);
    }

    @Transactional(readOnly = true)
    public List<LigneCommande> getLignesParCommande(Long commandeId) {
        getCommandeById(commandeId);
        return ligneCommandeRepository.findByCommandeId(commandeId);
    }
}

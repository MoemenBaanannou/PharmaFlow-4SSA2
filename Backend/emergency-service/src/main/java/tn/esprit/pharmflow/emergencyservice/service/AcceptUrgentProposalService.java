package tn.esprit.pharmflow.emergencyservice.service;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.Objects;

import feign.FeignException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import tn.esprit.pharmflow.emergencyservice.client.SupplierClient;
import tn.esprit.pharmflow.emergencyservice.client.UrgentOrderClient;
import tn.esprit.pharmflow.emergencyservice.client.UrgentOrderClient.OrderRequest;
import tn.esprit.pharmflow.emergencyservice.dto.DemandeUrgenteResponse;
import tn.esprit.pharmflow.emergencyservice.dto.OffreDisponibleResponse;
import tn.esprit.pharmflow.emergencyservice.entity.DemandeUrgente;
import tn.esprit.pharmflow.emergencyservice.entity.StatutDemandeUrgente;
import tn.esprit.pharmflow.emergencyservice.repository.DemandeUrgenteRepository;
import tn.esprit.pharmflow.emergencyservice.repository.PropositionFournisseurRepository;

@Service
public class AcceptUrgentProposalService {

    private final DemandeUrgenteRepository demandes;
    private final PropositionFournisseurRepository propositions;
    private final SupplierClient supplier;
    private final UrgentOrderClient orders;
    private final TransactionTemplate transactions;

    public AcceptUrgentProposalService(DemandeUrgenteRepository demandes, PropositionFournisseurRepository propositions,
            SupplierClient supplier, UrgentOrderClient orders, PlatformTransactionManager transactionManager) {
        this.demandes = demandes;
        this.propositions = propositions;
        this.supplier = supplier;
        this.orders = orders;
        this.transactions = new TransactionTemplate(transactionManager);
    }

    public DemandeUrgenteResponse accept(Long requestId, Long proposalId, Long pharmacistId, Integer quantity,
            BigDecimal price) {
        var acceptance = Objects.requireNonNull(transactions.execute(tx ->
                prepare(requestId, proposalId, pharmacistId, quantity, price)));
        if (acceptance.request().commandeId() != null) return acceptance.request();

        Long orderId = createOrder(requestId, acceptance.order());
        return transactions.execute(tx -> {
            var request = lockRequest(requestId);
            if (request.getCommandeId() != null && !orderId.equals(request.getCommandeId())) {
                throw conflict("A different order is already linked to this emergency");
            }
            request.linkOrder(orderId);
            return DemandeUrgenteService.toResponse(request);
        });
    }

    private Acceptance prepare(Long requestId, Long proposalId, Long pharmacistId, Integer quantity, BigDecimal price) {
        var request = lockRequest(requestId);
        if (!pharmacistId.equals(request.getPharmacienUserId())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }

        Long chosen = request.getPropositionRetenueId();
        if (chosen != null && !proposalId.equals(chosen)) {
            throw conflict("A different proposal was already selected");
        }
        if (proposalId.equals(chosen) && request.getCommandeId() != null) {
            return new Acceptance(DemandeUrgenteService.toResponse(request), null);
        }
        if (request.getStatut() != StatutDemandeUrgente.OUVERTE || request.getCommandeId() != null) {
            throw conflict("Emergency request is no longer open");
        }

        var proposal = propositions.findByIdAndDemandeUrgente_Id(proposalId, requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (!quantity.equals(proposal.getQuantiteProposee()) || price.compareTo(proposal.getPrixUnitaire()) != 0
                || proposal.getQuantiteProposee() < request.getQuantite()) {
            throw conflict("The proposal terms changed or do not cover the requested quantity");
        }
        if (chosen == null) {
            Long offerId = findOffer(request.getMedicamentId(), proposal.getFournisseurUserId(), quantity, price);
            request.selectProposal(proposalId, offerId);
        }
        var order = new OrderRequest(proposalId, pharmacistId, request.getOffreRetenueId(), quantity, price);
        return new Acceptance(DemandeUrgenteService.toResponse(request), order);
    }

    private Long findOffer(Long medicineId, Long supplierId, Integer quantity, BigDecimal price) {
        try {
            var offers = supplier.findAvailableOffers(medicineId, quantity);
            if (offers == null) throw new ResponseStatusException(HttpStatus.BAD_GATEWAY);
            return offers.stream()
                    .filter(offer -> supplierId.equals(offer.fournisseurUserId()))
                    .min(Comparator.<OffreDisponibleResponse, Boolean>comparing(
                            offer -> price.compareTo(offer.prixUnitaire()) != 0)
                            .thenComparing(OffreDisponibleResponse::offreId))
                    .map(OffreDisponibleResponse::offreId)
                    .orElseThrow(() -> conflict("The supplier no longer has enough stock for this proposal"));
        } catch (FeignException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Supplier Service is unavailable", ex);
        }
    }

    private Long createOrder(Long requestId, OrderRequest order) {
        try {
            var response = orders.create(requestId, order);
            if (response == null || response.id() == null || response.id() <= 0) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Invalid response from Order Service");
            }
            return response.id();
        } catch (FeignException ex) {
            if (ex.status() == 409) throw conflict("Order Service already recorded a different proposal");
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Order creation could not be confirmed. Retry the same proposal.", ex);
        }
    }

    private DemandeUrgente lockRequest(Long requestId) {
        return demandes.findByIdForUpdate(requestId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private static ResponseStatusException conflict(String message) {
        return new ResponseStatusException(HttpStatus.CONFLICT, message);
    }

    private record Acceptance(DemandeUrgenteResponse request, OrderRequest order) {
    }
}

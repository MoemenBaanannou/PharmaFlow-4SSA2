package tn.pharmaflow.supplier_service.service;

import feign.FeignException;
import feign.RetryableException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import tn.pharmaflow.supplier_service.client.EmergencyProposalClient;
import tn.pharmaflow.supplier_service.client.EmergencyProposalClient.EmergencyRequest;
import tn.pharmaflow.supplier_service.client.EmergencyProposalClient.ProposalRequest;
import tn.pharmaflow.supplier_service.client.EmergencyProposalClient.ProposalResponse;
import tn.pharmaflow.supplier_service.repository.OffreProduitRepository;

@Service
public class EmergencyProposalService {

    private final EmergencyProposalClient emergency;
    private final OffreProduitRepository offers;

    public EmergencyProposalService(EmergencyProposalClient emergency, OffreProduitRepository offers) {
        this.emergency = emergency;
        this.offers = offers;
    }

    public ProposalResponse submit(Long id, ProposalRequest proposal) {
        try {
            EmergencyRequest request = emergency.findRequest(id);
            if (request == null || request.medicamentId() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Emergency returned an invalid request");
            }

            boolean available = offers.existsByMedicamentIdAndFournisseurUserIdAndPrixUnitaireAndQuantiteDisponibleGreaterThanEqualAndActiveTrue(
                    request.medicamentId(), proposal.fournisseurUserId(), proposal.prixUnitaire(), proposal.quantiteProposee());
            if (!available) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "No Supplier offer matches the proposal");
            }

            ProposalResponse response = emergency.submit(id, proposal);
            if (response == null || response.id() == null) {
                throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Emergency returned an invalid proposal");
            }
            return response;
        } catch (RetryableException ex) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Emergency service is unavailable", ex);
        } catch (FeignException ex) {
            HttpStatus status = switch (ex.status()) {
                case 400 -> HttpStatus.BAD_REQUEST;
                case 404 -> HttpStatus.NOT_FOUND;
                case 409 -> HttpStatus.CONFLICT;
                case 503 -> HttpStatus.SERVICE_UNAVAILABLE;
                default -> HttpStatus.BAD_GATEWAY;
            };
            throw new ResponseStatusException(status, "Emergency service could not accept the proposal", ex);
        }
    }
}

package tn.pharmaflow.supplier_service.service;

import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.UUID;

import feign.FeignException;
import feign.RetryableException;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tn.pharmaflow.supplier_service.client.InventoryClient;
import tn.pharmaflow.supplier_service.config.InventoryProperties;
import tn.pharmaflow.supplier_service.exception.InventoryException;

@Service
public class InventoryVerificationService {
    private final ObjectProvider<InventoryClient> clients;
    private final InventoryProperties proprietes;

    public InventoryVerificationService(ObjectProvider<InventoryClient> clients, InventoryProperties proprietes) {
        this.clients = clients;
        this.proprietes = proprietes;
    }

    @Transactional(propagation = Propagation.NEVER)
    public void verifierMedicament(UUID id) {
        ValidationMetier.requis(id, "medicamentIdExterne");
        if (proprietes.url().isBlank() && !proprietes.discoveryEnabled()) {
            throw new InventoryException("INVENTORY_NON_CONFIGURE", 503, null, "L'URL Inventory n'est pas configuree.");
        }
        InventoryClient client;
        try {
            client = clients.getObject();
        } catch (BeansException | IllegalStateException exception) {
            throw new InventoryException("INVENTORY_CONFIGURATION_INVALIDE", 503, null,
                    "Le client Inventory ne peut pas etre initialise.", exception);
        }
        try {
            var medicament = client.consulterMedicament(id);
            if (medicament == null || !id.equals(medicament.id())) {
                throw new InventoryException("INVENTORY_REPONSE_INVALIDE", 502, null,
                        "Inventory n'a pas retourne l'identifiant du medicament demande.");
            }
        } catch (RetryableException exception) {
            boolean timeout = estTimeout(exception);
            throw new InventoryException(timeout ? "INVENTORY_TIMEOUT" : "INVENTORY_INJOIGNABLE", 503, null,
                    timeout ? "Delai de communication Inventory depasse." : "Inventory est injoignable.", exception);
        } catch (FeignException exception) {
            throw new InventoryException("INVENTORY_REPONSE_INVALIDE", 502, exception.status(),
                    "La reponse Inventory ne respecte pas le contrat attendu.", exception);
        }
    }

    private boolean estTimeout(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof SocketTimeoutException || cause instanceof HttpTimeoutException) {
                return true;
            }
        }
        return false;
    }
}

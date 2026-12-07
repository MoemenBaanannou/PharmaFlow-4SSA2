package tn.pharmaflow.supplier_service.client;

import feign.Response;
import feign.codec.ErrorDecoder;
import tn.pharmaflow.supplier_service.exception.InventoryException;

// Le contrat /exists repond toujours 200 (true/false) pour un id valide.
// Tout autre statut est donc une panne ou une incompatibilite, jamais une absence de medicament.
public class InventoryErrorDecoder implements ErrorDecoder {

    @Override
    public Exception decode(String methode, Response reponse) {
        int statut = reponse.status();
        return switch (statut) {
            case 400 -> erreur("INVENTORY_REQUETE_REJETEE", 502, statut, "Inventory a rejete le contrat de requete (400).");
            case 401 -> erreur("INVENTORY_AUTHENTIFICATION_REFUSEE", 502, statut, "L'authentification interservices Inventory est refusee (401).");
            case 403 -> erreur("INVENTORY_ACCES_REFUSE", 502, statut, "Inventory refuse l'acces interservices (403).");
            case 404 -> erreur("INVENTORY_CONTRAT_INVALIDE", 502, statut,
                    "Route Inventory introuvable (404); un 404 ne prouve pas l'absence d'un medicament.");
            case 408, 504 -> erreur("INVENTORY_TIMEOUT", 503, statut, "Inventory n'a pas repondu dans le delai attendu.");
            case 429 -> erreur("INVENTORY_SATURE", 503, statut, "Inventory est temporairement sature.");
            default -> statut >= 500
                    ? erreur("INVENTORY_INDISPONIBLE", 503, statut, "Inventory rencontre une erreur serveur.")
                    : erreur("INVENTORY_CONTRAT_INVALIDE", 502, statut, "Reponse HTTP Inventory incompatible avec le contrat.");
        };
    }

    private InventoryException erreur(String code, int local, int distant, String message) {
        return new InventoryException(code, local, distant, message);
    }
}

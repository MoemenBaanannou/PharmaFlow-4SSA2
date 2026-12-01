package tn.pharmaflow.supplier_service.client;

import java.io.IOException;
import java.net.URI;
import java.util.UUID;

import feign.Response;
import feign.codec.ErrorDecoder;
import tools.jackson.databind.json.JsonMapper;
import tn.pharmaflow.supplier_service.dto.inventory.InventoryErreurResponseDTO;
import tn.pharmaflow.supplier_service.exception.InventoryException;

public class InventoryErrorDecoder implements ErrorDecoder {
    private final JsonMapper json;

    public InventoryErrorDecoder(JsonMapper json) {
        this.json = json;
    }

    @Override
    public Exception decode(String methode, Response reponse) {
        int statut = reponse.status();
        if (statut == 404) {
            return decoderAbsence(reponse);
        }
        return switch (statut) {
            case 400 -> erreur("INVENTORY_REQUETE_REJETEE", 502, statut, "Inventory a rejete le contrat de requete (400).");
            case 401 -> erreur("INVENTORY_AUTHENTIFICATION_REFUSEE", 502, statut, "L'authentification interservices Inventory est refusee (401).");
            case 403 -> erreur("INVENTORY_ACCES_REFUSE", 502, statut, "Inventory refuse l'acces interservices (403).");
            case 408, 504 -> erreur("INVENTORY_TIMEOUT", 503, statut, "Inventory n'a pas repondu dans le delai attendu.");
            case 429 -> erreur("INVENTORY_SATURE", 503, statut, "Inventory est temporairement sature.");
            default -> statut >= 500
                    ? erreur("INVENTORY_INDISPONIBLE", 503, statut, "Inventory rencontre une erreur serveur.")
                    : erreur("INVENTORY_CONTRAT_INVALIDE", 502, statut, "Reponse HTTP Inventory incompatible avec le contrat.");
        };
    }

    private InventoryException decoderAbsence(Response reponse) {
        if (reponse.body() != null) {
            try (var flux = reponse.body().asInputStream()) {
                byte[] corps = flux.readNBytes(8193);
                if (corps.length <= 8192) {
                    InventoryErreurResponseDTO erreur = json.readValue(corps, InventoryErreurResponseDTO.class);
                    String chemin = URI.create(reponse.request().url()).getPath();
                    UUID demande = UUID.fromString(chemin.substring(chemin.lastIndexOf('/') + 1));
                    if (erreur != null && "MEDICAMENT_INTROUVABLE".equals(erreur.code()) && demande.equals(erreur.id())) {
                        return erreur("MEDICAMENT_INTROUVABLE", 404, 404, "Le medicament demande est absent du referentiel Inventory.");
                    }
                }
            } catch (IOException | RuntimeException exception) {
                // Un 404 de route ou une page HTML ne prouve pas l'absence d'un medicament.
            }
        }
        return erreur("INVENTORY_CONTRAT_INVALIDE", 502, 404,
                "Inventory retourne 404 sans l'erreur metier attendue; verifier le contrat et la route.");
    }

    private InventoryException erreur(String code, int local, int distant, String message) {
        return new InventoryException(code, local, distant, message);
    }
}

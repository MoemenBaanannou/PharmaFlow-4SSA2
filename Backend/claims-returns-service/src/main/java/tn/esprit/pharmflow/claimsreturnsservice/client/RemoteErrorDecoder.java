package tn.esprit.pharmflow.claimsreturnsservice.client;

import feign.Response;
import feign.codec.ErrorDecoder;
import org.springframework.stereotype.Component;
import tn.esprit.pharmflow.claimsreturnsservice.exception.*;

/**
 * Translates the HTTP status of a remote answer into one of our exceptions.
 * Registered as a bean, so every Feign client uses it.
 * methodKey looks like "OrderClient#getCommande(Long)": its prefix tells which resource was missing.
 */
@Component
public class RemoteErrorDecoder implements ErrorDecoder {

    private final ErrorDecoder defaultDecoder = new ErrorDecoder.Default();

    @Override
    public Exception decode(String methodKey, Response response) {
        int status = response.status();
        String cible = methodKey + " -> HTTP " + status;
        if (status == 404) {
            return introuvable(methodKey, cible);
        }
        if (status == 409) {
            return new ConflitDistantException("Remote conflict: " + cible);
        }
        if (status >= 500) {
            return new ServiceIndisponibleException("Remote service error: " + cible);
        }
        return defaultDecoder.decode(methodKey, response);
    }

    private RessourceDistanteIntrouvableException introuvable(String methodKey, String cible) {
        if (methodKey.startsWith("OrderClient")) {
            return new CommandeIntrouvableException("Order not found (" + cible + ")");
        }
        if (methodKey.startsWith("DeliveryClient")) {
            return new LivraisonIntrouvableException("Delivery not found (" + cible + ")");
        }
        if (methodKey.startsWith("InventoryClient")) {
            return new LotIntrouvableException("Lot not found (" + cible + ")");
        }
        return new FournisseurIntrouvableException("Supplier not found (" + cible + ")");
    }
}

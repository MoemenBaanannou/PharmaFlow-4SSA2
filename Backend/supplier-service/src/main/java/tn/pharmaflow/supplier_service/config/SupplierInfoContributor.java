package tn.pharmaflow.supplier_service.config;

import java.util.Map;
import org.springframework.boot.actuate.info.Info;
import org.springframework.boot.actuate.info.InfoContributor;
import org.springframework.stereotype.Component;

@Component
public class SupplierInfoContributor implements InfoContributor {
    @Override
    public void contribute(Info.Builder constructeur) {
        constructeur.withDetail("application", Map.of("nom", "supplier-service", "contratInventory", "provisoire"));
    }
}

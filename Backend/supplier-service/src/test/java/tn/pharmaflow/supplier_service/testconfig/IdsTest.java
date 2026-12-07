package tn.pharmaflow.supplier_service.testconfig;

import java.util.concurrent.ThreadLocalRandom;

// Identifiants de test pour le referentiel Pharmacy Inventory (ids Long positifs).
public final class IdsTest {
    private IdsTest() {
    }

    public static Long medicament() {
        return ThreadLocalRandom.current().nextLong(1, Long.MAX_VALUE);
    }
}

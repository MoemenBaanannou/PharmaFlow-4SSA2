import { InjectionToken } from '@angular/core';

/**
 * Configuration du module Supplier.
 *
 * apiBaseUrl : vide = chemins relatifs (/api/offres...) servis par le proxy de dev
 * (proxy.conf.json -> Supplier 8081). C'est un SUBSTITUT TEMPORAIRE a la Gateway, dont la
 * route actuelle /api/suppliers/** ne correspond pas aux chemins de Supplier. Quand la route
 * Gateway sera validee, il suffira de changer apiBaseUrl (ex. http://localhost:8080).
 *
 * Keycloak : realm et client PROVISOIRES du poste local (client public + PKCE, aucun secret).
 */
export interface SupplierConfig {
  apiBaseUrl: string;
  keycloak: { url: string; realm: string; clientId: string };
  roles: { fournisseur: string; pharmacien: string; administrateur: string };
  fournisseurIdClaim: string;
}

export const SUPPLIER_CONFIG_PAR_DEFAUT: SupplierConfig = {
  apiBaseUrl: '',
  keycloak: { url: 'http://localhost:8180', realm: 'pharmaflow', clientId: 'pharmaflow-frontend' },
  roles: { fournisseur: 'FOURNISSEUR', pharmacien: 'PHARMACIEN', administrateur: 'ADMIN' },
  fournisseurIdClaim: 'fournisseur_id',
};

export const SUPPLIER_CONFIG = new InjectionToken<SupplierConfig>('SUPPLIER_CONFIG', {
  providedIn: 'root',
  factory: () => SUPPLIER_CONFIG_PAR_DEFAUT,
});

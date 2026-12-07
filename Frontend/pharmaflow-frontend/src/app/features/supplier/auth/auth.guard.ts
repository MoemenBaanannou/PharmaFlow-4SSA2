import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { OidcAuthService } from './oidc-auth.service';

/** Sans session : redirection vers Keycloak, puis retour a la page demandee. */
export const connexionRequiseGuard: CanActivateFn = async (_route, etat) => {
  const auth = inject(OidcAuthService);
  if (auth.connecte()) return true;
  await auth.connecter(etat.url);
  return false;
};

/** Ecrans de gestion reserves au role fournisseur (confort d'interface ; Supplier controle aussi). */
export const fournisseurRequisGuard: CanActivateFn = () => {
  const auth = inject(OidcAuthService);
  return auth.estFournisseur() ? true : inject(Router).parseUrl('/supplier/catalogue');
};

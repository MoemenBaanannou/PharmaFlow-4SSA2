import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { from, switchMap, tap } from 'rxjs';
import { SUPPLIER_CONFIG } from '../supplier.config';
import { OidcAuthService } from './oidc-auth.service';

/** Ajoute le jeton Bearer UNIQUEMENT aux appels de l'API Supplier (jamais a un autre domaine). */
export const supplierAuthInterceptor: HttpInterceptorFn = (requete, suivant) => {
  const config = inject(SUPPLIER_CONFIG);
  const auth = inject(OidcAuthService);
  const cible = `${config.apiBaseUrl}/api/offres`;
  if (!requete.url.startsWith(cible)) return suivant(requete);
  return from(auth.jetonAcces()).pipe(
    switchMap((jeton) =>
      suivant(jeton ? requete.clone({ setHeaders: { Authorization: `Bearer ${jeton}` } }) : requete),
    ),
    tap({
      error: (e: unknown) => {
        if (e instanceof HttpErrorResponse && e.status === 401) auth.oublierSession();
      },
    }),
  );
};

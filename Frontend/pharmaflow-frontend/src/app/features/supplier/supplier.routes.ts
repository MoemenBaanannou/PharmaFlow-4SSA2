import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { inject } from '@angular/core';
import { Routes } from '@angular/router';
import { OffresApiService } from './api/offres-api.service';
import { connexionRequiseGuard, fournisseurRequisGuard } from './auth/auth.guard';
import { supplierAuthInterceptor } from './auth/auth.interceptor';
import { OidcAuthService } from './auth/oidc-auth.service';
import { CallbackComponent } from './pages/callback.component';
import { ConnexionComponent } from './pages/connexion.component';
import { SupplierShellComponent } from './pages/supplier-shell.component';

/**
 * Routes du perimetre Supplier, chargees a la demande sous /supplier.
 * HttpClient et son intercepteur sont fournis ICI : le reste de l'application n'est pas touche.
 */
export const SUPPLIER_ROUTES: Routes = [
  {
    path: '',
    component: SupplierShellComponent,
    providers: [provideHttpClient(withInterceptors([supplierAuthInterceptor])), OffresApiService],
    children: [
      { path: 'callback', component: CallbackComponent },
      { path: 'connexion', component: ConnexionComponent },
      {
        // Les redirections passent avant les guards : sans session on part d'abord se connecter.
        path: '',
        pathMatch: 'full',
        redirectTo: () => {
          const auth = inject(OidcAuthService);
          if (!auth.connecte()) return 'connexion';
          return auth.estFournisseur() ? 'mes-offres' : 'catalogue';
        },
      },
      {
        path: '',
        canActivateChild: [connexionRequiseGuard],
        children: [
          { path: 'mes-offres', canActivate: [fournisseurRequisGuard], loadComponent: () => import('./pages/mes-offres.component').then((m) => m.MesOffresComponent) },
          { path: 'offres/nouvelle', canActivate: [fournisseurRequisGuard], loadComponent: () => import('./pages/offre-form.component').then((m) => m.OffreFormComponent) },
          { path: 'offres/:id/modifier', canActivate: [fournisseurRequisGuard], loadComponent: () => import('./pages/offre-form.component').then((m) => m.OffreFormComponent) },
          { path: 'catalogue', loadComponent: () => import('./pages/catalogue.component').then((m) => m.CatalogueComponent) },
        ],
      },
    ],
  },
];

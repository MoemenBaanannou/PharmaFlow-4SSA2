import { Routes } from '@angular/router';

export const routes: Routes = [
  // Perimetre Supplier (offres fournisseurs) : routes chargees a la demande.
  { path: 'supplier', loadChildren: () => import('./features/supplier/supplier.routes').then((m) => m.SUPPLIER_ROUTES) },
];

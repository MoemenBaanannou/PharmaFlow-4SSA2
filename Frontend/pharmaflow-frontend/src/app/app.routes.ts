import { inject } from '@angular/core';
import { CanActivateFn, Route, Router, Routes } from '@angular/router';

import { UserApi } from './pages/user/user-api';
import { DemoAccess } from './shared/demo-access';
import { inboxPath, inboxRoles } from './shared/demo-inbox';
import { accessPath, profilePath, workspaceAccess, WorkspaceRole } from './shared/workspace-access';

type PageLink = { path: string; label: string; icon: string };

const page = (path: string, label: string, icon: string, loadComponent: Route['loadComponent']) => ({
  path,
  pathMatch: 'full' as const,
  title: `${label} | PharmFlow`,
  data: { label, icon },
  loadComponent,
});

const serviceRoutes = [
  page(workspaceAccess.admin.prefix, 'Urgences', '✦', () => import('./pages/emergency/emergency').then(module => module.EmergencyDashboard)),
  page('fournisseurs', 'Fournisseurs', '◇', () => import('./pages/supplier/supplier.page').then(module => module.SupplierPage)),
  page('stocks', 'Stocks', '▦', () => import('./pages/inventory/inventory.page').then(module => module.InventoryPage)),
  page('commandes', 'Commandes', '▤', () => import('./pages/order/order.page').then(module => module.OrderPage)),
  page('livraisons', 'Livraisons', '➜', () => import('./pages/delivery/delivery.page').then(module => module.DeliveryPage)),
  page('campagnes', 'Campagnes', '✿', () => import('./pages/campaign/campaign.page').then(module => module.CampaignPage)),
  page('reclamations', 'Réclamations', '⚑', () => import('./pages/claims-returns/claims-returns.page').then(module => module.ClaimsReturnsPage)),
  page('utilisateurs', 'Utilisateurs', '◎', () => import('./pages/user/user.page').then(module => module.UserPage)),
  page('notifications', 'Notifications', '♢', () => import('./pages/notification/notification.page').then(module => module.NotificationPage)),
];

export const pageLinks: PageLink[] = serviceRoutes.map(({ path, data }) => ({ path, ...data }));

const accessRoutes: Routes = Object.values(workspaceAccess).flatMap(workspace =>
  (['login', 'register'] as const).filter(mode => workspace.role !== 'admin' || mode === 'login').map(mode => ({
    path: accessPath(workspace.role, mode).slice(1),
    title: `${mode === 'login' ? 'Connexion' : 'Inscription'} · ${workspace.label} | PharmFlow`,
    data: { role: workspace.role, mode },
    loadComponent: () => import('./pages/access/access-page').then(module => module.AccessPage),
  })),
);

const restoreWorkspace = (role: Exclude<WorkspaceRole, 'admin'>): CanActivateFn => async () => {
  await inject(DemoAccess).restore(role);
  return true;
};

const inboxRoutes: Routes = inboxRoles.map(role => ({
  path: inboxPath(role).slice(1),
  title: `Notifications · ${workspaceAccess[role].label} | PharmFlow`,
  data: { role },
  canActivate: [restoreWorkspace(role)],
  loadComponent: () => import('./pages/front-inbox/front-inbox').then(module => module.FrontInbox),
}));

const profileRoute = (role: WorkspaceRole): Route => ({
  path: profilePath(role).slice(1),
  title: `Mon profil · ${workspaceAccess[role].label} | PharmFlow`,
  data: { role },
  canActivate: role === 'admin' ? undefined : [restoreWorkspace(role)],
  loadComponent: () => import('./pages/profile/profile').then(module => module.ProfilePage),
});

export const routes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    title: 'PharmFlow · Accueil',
    loadComponent: () => import('./pages/welcome/welcome').then(module => module.WelcomePage),
  },
  {
    path: 'evenements',
    pathMatch: 'full',
    title: 'Campagnes et événements | PharmFlow',
    loadComponent: () => import('./pages/campaign/campaign-public').then(module => module.CampaignPublic),
  },
  {
    path: 'evenements/:id',
    title: 'Événement | PharmFlow',
    loadComponent: () => import('./pages/campaign/campaign-public').then(module => module.CampaignPublic),
  },
  {
    path: 'pharmacie/campagnes',
    title: 'Campagnes de ma pharmacie | PharmFlow',
    data: { campaigns: true },
    canActivate: [restoreWorkspace('pharmacist')],
    loadComponent: () => import('./pages/pharmacist/pharmacist').then(module => module.PharmacistPage),
  },
  profileRoute('pharmacist'),
  profileRoute('supplier'),
  profileRoute('logistics'),
  ...inboxRoutes,
  ...accessRoutes,
  { path: 'administration/inscription', redirectTo: 'administration/connexion', pathMatch: 'full' },
  {
    path: 'pharmacie',
    pathMatch: 'full',
    title: 'Espace pharmacien | PharmFlow',
    canActivate: [restoreWorkspace('pharmacist')],
    loadComponent: () => import('./pages/pharmacist/pharmacist').then(module => module.PharmacistPage),
  },
  {
    path: workspaceAccess.logistics.prefix,
    pathMatch: 'full',
    title: 'Espace logistique | PharmFlow',
    canActivate: [restoreWorkspace('logistics')],
    loadComponent: () => import('./pages/logistics/logistics').then(module => module.LogisticsWorkspace),
  },
  {
    path: 'espace-fournisseur',
    pathMatch: 'full',
    title: 'Espace fournisseur | PharmFlow',
    canActivate: [restoreWorkspace('supplier')],
    loadComponent: () => import('./pages/supplier-workspace/supplier-workspace').then(module => module.SupplierWorkspace),
  },
  {
    path: '',
    canActivateChild: [async (_route, state) => {
      const users = inject(UserApi);
      const router = inject(Router);
      return await users.restore()
        ? true
        : router.createUrlTree([accessPath('admin', 'login')], { queryParams: { retour: state.url } });
    }],
    loadComponent: () => import('./back-office/back-office').then(module => module.BackOffice),
    children: [...serviceRoutes, profileRoute('admin')],
  },
  { path: '**', redirectTo: '' },
];

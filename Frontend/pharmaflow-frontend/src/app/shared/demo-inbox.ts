import { inject, Injectable, signal } from '@angular/core';

import { DemoAccess } from './demo-access';
import { defaultPharmacyId, DemoPharmacyId } from './demo-pharmacies';
import { workspaceAccess } from './workspace-access';

export const inboxRoles = ['pharmacist', 'supplier', 'logistics'] as const;
export type InboxRole = typeof inboxRoles[number];
export type NotificationKind = 'request' | 'proposal' | 'order' | 'delivery' | 'claim' | 'reservation';

type Recipient =
  | { role: 'pharmacist'; pharmacyId?: DemoPharmacyId }
  | { role: 'supplier' }
  | { role: 'logistics'; orderId: number };

type NewEntry = Recipient & {
  kind: NotificationKind;
  title: string;
  message: string;
  requestId: number;
  claimId?: number;
};

export type InboxEntry = NewEntry & { id: number; date: string; read: boolean };

export const inboxPath = (role: InboxRole): string => `${workspaceAccess[role].home}/notifications`;

export function inboxTarget(entry: InboxEntry): { [key: string]: number } {
  if (entry.role === 'logistics') return { livraison: entry.orderId };
  if (entry.role === 'supplier') return { demande: entry.requestId };
  if (entry.kind === 'claim' && entry.claimId !== undefined) return { reclamation: entry.claimId };
  if (entry.kind === 'order') return { commande: entry.requestId };
  if (entry.kind === 'delivery') return { livraison: entry.requestId };
  return { offres: entry.requestId };
}

const initialInbox: InboxEntry[] = [
  { id: 7, role: 'logistics', kind: 'delivery', title: 'Livraison à affecter', message: 'La commande CMD-302 est prête à enlever pour la Pharmacie El Manar.', requestId: 202, orderId: 302, date: '01 déc. · 09:15', read: false },
  { id: 5, role: 'pharmacist', kind: 'proposal', title: 'Nouvelles propositions fournisseurs', message: 'Deux offres sont disponibles pour votre demande d’insuline glargine.', requestId: 206, date: '01 déc. · 10:35', read: false },
  { id: 4, role: 'pharmacist', kind: 'delivery', title: 'Livraison en cours', message: 'La commande CMD-305 pour l’amoxicilline est en cours de livraison.', requestId: 205, date: '30 nov. · 16:32', read: false },
  { id: 3, role: 'supplier', kind: 'order', title: 'Votre proposition a été retenue', message: 'La Pharmacie El Manar a choisi votre offre pour la commande CMD-305.', requestId: 205, date: '30 nov. · 11:20', read: true },
  { id: 2, role: 'supplier', kind: 'request', title: 'Nouvelle demande compatible', message: 'La Pharmacie El Manar recherche 90 unités de Paracétamol 1 g.', requestId: 203, date: '29 nov. · 10:12', read: false },
  { id: 1, role: 'pharmacist', kind: 'delivery', title: 'Livraison réceptionnée', message: 'La réception de la commande CMD-304 pour le salbutamol a été enregistrée.', requestId: 204, date: '29 nov. · 09:18', read: true },
];

@Injectable({ providedIn: 'root' })
export class DemoInbox {
  private readonly access = inject(DemoAccess);
  private readonly entries = signal(initialInbox);
  private nextId = 8;

  items(role: InboxRole): InboxEntry[] {
    return this.entries().filter(entry => this.isFor(entry, role));
  }

  unreadCount(role: InboxRole): number {
    return this.items(role).filter(entry => !entry.read).length;
  }

  publish(entry: NewEntry): void {
    const now = new Date();
    const day = new Intl.DateTimeFormat('fr-FR', { day: '2-digit', month: 'short' }).format(now);
    const time = new Intl.DateTimeFormat('fr-FR', { hour: '2-digit', minute: '2-digit' }).format(now);
    this.entries.update(entries => [{ ...entry, id: this.nextId++, date: `${day} · ${time}`, read: false }, ...entries]);
  }

  markRead(role: InboxRole, id?: number): void {
    this.entries.update(entries => entries.map(entry =>
      this.isFor(entry, role) && !entry.read && (id === undefined || entry.id === id) ? { ...entry, read: true } : entry,
    ));
  }

  private isFor(entry: InboxEntry, role: InboxRole): boolean {
    if (entry.role !== role) return false;
    if (entry.role === 'pharmacist') return (entry.pharmacyId ?? defaultPharmacyId) === this.access.pharmacyId();
    return true;
  }
}

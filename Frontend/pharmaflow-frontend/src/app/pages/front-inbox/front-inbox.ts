import { Component, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';

import { DemoInbox, InboxEntry, inboxTarget, InboxRole } from '../../shared/demo-inbox';
import { workspaceAccess } from '../../shared/workspace-access';

@Component({
  selector: 'app-front-inbox',
  imports: [RouterLink],
  templateUrl: './front-inbox.html',
})
export class FrontInbox {
  private readonly inbox = inject(DemoInbox);
  protected readonly role = inject(ActivatedRoute).snapshot.data['role'] as InboxRole;
  protected readonly workspace = workspaceAccess[this.role];
  protected readonly target = inboxTarget;
  protected readonly deliveryInbox = this.role === 'logistics';
  protected readonly filter = signal<'all' | 'unread'>('all');
  protected readonly entries = computed(() => this.inbox.items(this.role));
  protected readonly unread = computed(() => this.inbox.unreadCount(this.role));
  protected readonly visible = computed(() => this.filter() === 'unread'
    ? this.entries().filter(entry => !entry.read)
    : this.entries());

  protected readonly kind = {
    request: { label: 'Demande urgente', icon: '✦' },
    proposal: { label: 'Proposition', icon: '◇' },
    order: { label: 'Commande', icon: '▤' },
    delivery: { label: 'Livraison', icon: '➜' },
    claim: { label: 'Réclamation', icon: '⚑' },
    reservation: { label: 'Réservation', icon: '◇' },
  };

  protected reference(entry: InboxEntry): string {
    if ('orderId' in entry) return `CMD-${entry.orderId}`;
    return entry.claimId === undefined ? `URG-${entry.requestId}` : `REC-${entry.claimId}`;
  }

  protected markRead(id?: number): void {
    this.inbox.markRead(this.role, id);
  }
}

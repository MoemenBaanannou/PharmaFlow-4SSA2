import { Component, computed, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';

import { DemoInbox, inboxPath, InboxRole } from './demo-inbox';

@Component({
  selector: 'app-inbox-link',
  imports: [RouterLink],
  template: `
    <a class="ph-admin inbox-link" [routerLink]="path()" [attr.aria-label]="label()" title="Notifications">
      <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8"
           stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false">
        <path d="M18 8a6 6 0 0 0-12 0c0 7-3 7-3 9h18c0-2-3-2-3-9Z" />
        <path d="M10 21h4" />
      </svg>
      @if (unread(); as count) {
        <span class="inbox-count" aria-hidden="true">{{ count > 99 ? '99+' : count }}</span>
      }
    </a>
  `,
})
export class InboxLink {
  readonly role = input.required<InboxRole>();
  private readonly inbox = inject(DemoInbox);

  protected readonly path = computed(() => inboxPath(this.role()));
  protected readonly unread = computed(() => this.inbox.unreadCount(this.role()));
  protected readonly label = computed(() => {
    const count = this.unread();
    if (count === 0) return 'Notifications';
    return count === 1 ? 'Notifications, 1 non lue' : 'Notifications, ' + count + ' non lues';
  });
}

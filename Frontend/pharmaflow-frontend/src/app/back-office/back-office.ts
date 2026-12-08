import { Component, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter, map } from 'rxjs';

import { pageLinks } from '../app.routes';
import { profilePath } from '../shared/workspace-access';

import { WorkspaceAccount } from '../shared/workspace-account';

@Component({
  selector: 'app-back-office',
  imports: [WorkspaceAccount, RouterLink, RouterLinkActive, RouterOutlet],
  templateUrl: './back-office.html',
})
export class BackOffice {
  protected readonly pages = pageLinks;

  private readonly router = inject(Router);
  private readonly url = toSignal(this.router.events.pipe(
    filter((event): event is NavigationEnd => event instanceof NavigationEnd),
    map(event => event.urlAfterRedirects),
  ), { initialValue: this.router.url });

  protected readonly activePage = computed(() => {
    const path = this.url().split(/[?#]/)[0];
    if (path === profilePath('admin')) return 'Mon profil';
    return this.pages.find(page => '/' + page.path === path)?.label ?? 'Urgences';
  });
}

import { Component, computed, inject, input, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';

import { UserApi } from '../pages/user/user-api';
import { demoPharmacyName } from './demo-pharmacies';
import { DemoAccess } from './demo-access';
import { accessPath, isStaffRole, profilePath, WorkspaceRole } from './workspace-access';

@Component({
  selector: 'app-workspace-account',
  imports: [RouterLink],
  templateUrl: './workspace-account.html',
  styleUrl: './workspace-account.css',
})
export class WorkspaceAccount {
  readonly role = input.required<WorkspaceRole>();
  private readonly demo = inject(DemoAccess);
  private readonly admin = inject(UserApi);
  private readonly router = inject(Router);
  protected readonly adminUsername = this.admin.username;
  protected readonly logoutError = signal('');

  protected readonly pharmacyName = demoPharmacyName;
  protected readonly staffRole = computed(() => isStaffRole(this.role()));
  protected readonly profile = computed(() => this.demo.profile(this.role()));
  protected readonly loginPath = computed(() => accessPath(this.role(), 'login'));
  protected readonly profilePath = computed(() => profilePath(this.role()));
  protected readonly registerPath = computed(() => accessPath(this.role(), 'register'));

  protected async logout(menu: HTMLDetailsElement): Promise<void> {
    this.logoutError.set('');
    const role = this.role();
    if (role === 'admin') {
      this.logoutError.set('');
      try {
        await this.admin.disconnect();
        await this.router.navigateByUrl(this.loginPath());
      } catch {
        this.logoutError.set('Déconnexion impossible. Réessayez.');
        return;
      }
    } else {
      try {
        await this.demo.logout(role);
      } catch {
        this.logoutError.set('Déconnexion impossible. Réessayez.');
        return;
      }
    }
    menu.open = false;
  }
}

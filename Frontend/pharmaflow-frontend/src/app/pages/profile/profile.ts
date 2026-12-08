import { Component, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';

import { UserApi } from '../user/user-api';
import { DemoAccess } from '../../shared/demo-access';
import { demoPharmacyName } from '../../shared/demo-pharmacies';
import { accessPath, workspaceAccess, WorkspaceRole } from '../../shared/workspace-access';

const roleNames: Record<WorkspaceRole, string> = {
  pharmacist: 'Pharmacien',
  supplier: 'Fournisseur',
  logistics: 'Responsable logistique',
  admin: 'Administrateur',
};

@Component({
  selector: 'app-profile',
  imports: [RouterLink],
  templateUrl: './profile.html',
})
export class ProfilePage {
  private readonly demo = inject(DemoAccess);
  private readonly admin = inject(UserApi);
  protected readonly adminUsername = this.admin.username;
  private readonly router = inject(Router);
  protected readonly role = inject(ActivatedRoute).snapshot.data['role'] as WorkspaceRole;
  protected readonly workspace = workspaceAccess[this.role];
  protected readonly roleName = roleNames[this.role];
  protected readonly loginPath = accessPath(this.role, 'login');
  protected readonly pharmacyName = demoPharmacyName;
  protected readonly profile = computed(() => this.demo.profile(this.role));
  protected readonly initials = computed(() => this.profile()?.name.trim().split(/\s+/)
    .slice(0, 2).map(word => [...word][0]).join('').toLocaleUpperCase('fr') ?? '');
  protected readonly error = signal('');

  protected async logout(): Promise<void> {
    this.error.set('');
    try {
      if (this.role === 'admin') await this.admin.disconnect();
      else await this.demo.logout(this.role);
    } catch {
      this.error.set('Déconnexion impossible. Réessayez.');
      return;
    }
    await this.router.navigateByUrl(this.loginPath);
  }
}

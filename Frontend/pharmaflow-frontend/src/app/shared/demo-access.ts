import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { inject, Injectable, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { defaultPharmacyId, demoPharmacyById, DemoPharmacyId } from './demo-pharmacies';
import { WorkspaceRole } from './workspace-access';

interface WorkspaceProfile {
  userId: number;
  name: string;
  email: string;
  pharmacyId?: DemoPharmacyId;
  managed: true;
}

interface Account {
  id: number;
  nom: string;
  email: string;
  pharmacieId: string | null;
}

type WorkspaceSession = Account & { csrfToken: string };

const endpoints = {
  pharmacist: '/api/users/pharmacists',
  supplier: '/api/users/suppliers',
  logistics: '/api/users/logistics',
} as const;

type PublicWorkspaceRole = keyof typeof endpoints;

@Injectable({ providedIn: 'root' })
export class DemoAccess {
  private readonly http = inject(HttpClient);
  private readonly active = signal<Partial<Record<WorkspaceRole, WorkspaceProfile>>>({});

  profile(role: WorkspaceRole): WorkspaceProfile | undefined {
    return this.active()[role];
  }

  pharmacyId(): DemoPharmacyId {
    return this.profile('pharmacist')?.pharmacyId ?? defaultPharmacyId;
  }

  async login(role: PublicWorkspaceRole, email: string, password: string): Promise<void> {
    const account = await firstValueFrom(this.http.post<Account>(endpoints[role] + '/login', { email, password }));
    this.setProfile(role, account);
  }

  async register(role: PublicWorkspaceRole, name: string, email: string, password: string,
      pharmacyId?: DemoPharmacyId): Promise<void> {
    const account = await firstValueFrom(this.http.post<Account>(endpoints[role] + '/register', {
      nom: name, email: email.trim().toLowerCase(), password, pharmacieId: pharmacyId,
    }));
    if (role !== 'logistics') this.setProfile(role, account);
  }

  async restore(role: PublicWorkspaceRole): Promise<boolean> {
    try {
      const session = await this.session(role);
      this.setProfile(role, session);
      return !!this.profile(role);
    } catch {
      this.setProfile(role);
      return false;
    }
  }

  async logout(role: PublicWorkspaceRole): Promise<void> {
    try {
      const session = await this.session(role);
      await firstValueFrom(this.http.delete<void>(endpoints[role] + '/session', {
        headers: { 'X-CSRF-TOKEN': session.csrfToken },
      }));
    } catch (error) {
      if (!(error instanceof HttpErrorResponse) || error.status !== 401) throw error;
    }
    this.setProfile(role);
  }

  private session(role: PublicWorkspaceRole): Promise<WorkspaceSession> {
    return firstValueFrom(this.http.get<WorkspaceSession>(endpoints[role] + '/session'));
  }

  private setProfile(role: PublicWorkspaceRole, account?: Account): void {
    const pharmacy = account?.pharmacieId ? demoPharmacyById(account.pharmacieId) : undefined;
    const profile: WorkspaceProfile | undefined = account && (role !== 'pharmacist' || pharmacy)
      ? { userId: account.id, name: account.nom, email: account.email, pharmacyId: pharmacy?.id, managed: true }
      : undefined;
    this.active.update(active => ({ ...active, [role]: profile }));
  }
}

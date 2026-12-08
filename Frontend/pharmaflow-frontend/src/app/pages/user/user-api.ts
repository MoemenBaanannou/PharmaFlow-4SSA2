import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { computed, inject, Injectable, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { User, UserDetails, UserForm } from './user.data';

interface AdminSession {
  username: string;
  csrfToken: string;
}

@Injectable({ providedIn: 'root' })
export class UserApi {
  private readonly http = inject(HttpClient);
  private readonly path = '/api/users';
  private readonly sessionPath = this.path + '/session';
  private readonly admin = signal<AdminSession | undefined>(undefined);
  readonly username = computed(() => this.admin()?.username);

  async restore(): Promise<boolean> {
    try {
      this.admin.set(await firstValueFrom(this.http.get<AdminSession>(this.sessionPath)));
      return true;
    } catch {
      this.clearIdentity();
      return false;
    }
  }

  async connect(username: string, password: string): Promise<void> {
    const bytes = new TextEncoder().encode(username + ':' + password);
    const basic = btoa(Array.from(bytes, byte => String.fromCharCode(byte)).join(''));
    this.admin.set(await firstValueFrom(this.http.post<AdminSession>(this.sessionPath, null, {
      headers: { Authorization: 'Basic ' + basic },
    })));
  }

  async disconnect(): Promise<void> {
    try {
      await firstValueFrom(this.http.delete<void>(this.sessionPath, this.options));
    } catch (error) {
      if (!(error instanceof HttpErrorResponse) || (error.status !== 401 && error.status !== 403)
          || await this.restore()) throw error;
    }
    this.clearIdentity();
  }

  clearIdentity(): void {
    this.admin.set(undefined);
  }

  private get options() {
    return { headers: { 'X-CSRF-TOKEN': this.admin()?.csrfToken ?? '' } };
  }

  list(): Promise<User[]> {
    return firstValueFrom(this.http.get<User[]>(this.path));
  }

  save(details: UserForm, id?: number): Promise<User> {
    return firstValueFrom(id === undefined
      ? this.http.post<User>(this.path, details, this.options)
      : this.http.put<User>(this.path + '/' + id, details, this.options));
  }

  changeStatus(id: number, statut: UserDetails['statut']): Promise<User> {
    return firstValueFrom(this.http.patch<User>(this.path + '/' + id + '/status', { statut }, this.options));
  }

  remove(id: number): Promise<void> {
    return firstValueFrom(this.http.delete<void>(this.path + '/' + id, this.options));
  }
}

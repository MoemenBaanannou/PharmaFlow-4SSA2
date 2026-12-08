import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { Router } from '@angular/router';

import { demoPharmacies, demoPharmacyById } from '../../shared/demo-pharmacies';
import { UserApi } from './user-api';
import { User, UserDetails, UserForm, userRoles, userStatuses } from './user.data';

@Component({
  selector: 'app-user-page',
  templateUrl: './user.page.html',
  styleUrls: ['../../shared/workspace.css', './user.page.css'],
})
export class UserPage implements OnInit {
  private readonly api = inject(UserApi);
  private readonly router = inject(Router);
  protected readonly users = signal<User[]>([]);
  protected readonly username = this.api.username;
  protected readonly busy = signal(false);
  protected readonly error = signal('');
  protected readonly feedback = signal('');
  protected readonly query = signal('');
  protected readonly selected = signal<User | undefined>(undefined);
  protected readonly editorRole = signal<string | undefined>(undefined);
  protected readonly deleting = signal<User | undefined>(undefined);
  protected readonly roles = userRoles;
  protected readonly pharmacies = demoPharmacies;
  protected readonly pharmacyById = demoPharmacyById;
  protected readonly statuses = userStatuses;
  protected readonly roleOptions = Object.entries(userRoles);
  protected readonly statusOptions = Object.entries(userStatuses);

  protected readonly visible = computed(() => {
    const query = this.query().trim().toLowerCase();
    return this.users().filter(user =>
      `${user.nom} ${user.email} ${userRoles[user.role]}`.toLowerCase().includes(query),
    );
  });

  ngOnInit(): void {
    void this.refresh();
  }

  protected initials(name: string): string {
    return name.trim().split(/\s+/).slice(0, 2).map(part => [...part][0] ?? '').join('').toLocaleUpperCase('fr');
  }

  protected refresh(): Promise<void> {
    return this.perform(async () => this.users.set(await this.api.list()));
  }

  protected openEditor(dialog: HTMLDialogElement, form: HTMLFormElement, user?: User): void {
    this.error.set('');
    form.reset();
    this.selected.set(user);
    this.editorRole.set(user?.role);
    dialog.showModal();
  }

  protected save(event: SubmitEvent, form: HTMLFormElement, dialog: HTMLDialogElement): Promise<void> {
    event.preventDefault();
    const fields = new FormData(form);
    const initial = this.selected();
    const details: UserForm = {
      nom: String(fields.get('nom') ?? '').trim(),
      email: String(fields.get('email') ?? '').trim(),
      role: String(fields.get('role')) as UserDetails['role'],
      statut: String(fields.get('statut')) as UserDetails['statut'],
      password: String(fields.get('password') ?? '') || undefined,
      pharmacieId: String(fields.get('pharmacieId') ?? '') || undefined,
    };

    return this.perform(async () => {
      this.update(await this.api.save(details, initial?.id));
      this.feedback.set(initial ? 'Utilisateur mis à jour.' : 'Utilisateur créé.');
      dialog.close();
    }, dialog);
  }

  protected changeStatus(user: User): Promise<void> {
    const statut = user.statut === 'ACTIF' ? 'INACTIF' : 'ACTIF';
    return this.perform(async () => {
      this.update(await this.api.changeStatus(user.id, statut));
      this.feedback.set(statut === 'ACTIF' ? 'Compte activé.' : 'Compte désactivé.');
    });
  }

  protected openDelete(user: User, dialog: HTMLDialogElement): void {
    this.error.set('');
    this.deleting.set(user);
    dialog.showModal();
  }

  protected remove(user: User, dialog: HTMLDialogElement): Promise<void> {
    return this.perform(async () => {
      await this.api.remove(user.id);
      this.users.update(users => users.filter(row => row.id !== user.id));
      this.feedback.set('Utilisateur supprimé.');
      dialog.close();
    }, dialog);
  }

  private update(user: User): void {
    this.users.update(users => users.some(row => row.id === user.id)
      ? users.map(row => row.id === user.id ? user : row)
      : [...users, user]);
  }

  private async perform(action: () => Promise<void>, dialog?: HTMLDialogElement): Promise<void> {
    if (this.busy()) return;
    this.busy.set(true);
    this.error.set('');
    this.feedback.set('');
    try {
      await action();
    } catch (error) {
      const status = error instanceof HttpErrorResponse ? error.status : undefined;
      if (status === 401) {
        this.api.clearIdentity();
        dialog?.close();
        await this.router.navigate(['/administration/connexion'], { queryParams: { retour: '/utilisateurs' } });
        return;
      }
      const messages: Record<number, string> = {
        0: 'Impossible de joindre la passerelle. Vérifiez qu’elle est démarrée.',
        400: 'Vérifiez le nom, l’adresse e-mail, le rôle et le statut.',
        403: 'Vos identifiants ne permettent pas cette opération.',
        404: 'Utilisateur introuvable. Actualisez la liste.',
        409: 'Cette adresse e-mail est déjà utilisée.',
        502: 'La passerelle ne peut pas joindre le service utilisateurs.',
        503: 'Service utilisateurs indisponible. Vérifiez son inscription dans Eureka.',
        504: 'Le service utilisateurs ne répond pas. Réessayez.',
      };
      this.error.set(messages[status ?? -1] ?? 'Cette opération a échoué. Réessayez.');
    } finally {
      this.busy.set(false);
    }
  }
}

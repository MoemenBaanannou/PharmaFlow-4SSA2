import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';

import { UserApi } from '../user/user-api';
import { demoPharmacies, demoPharmacyById } from '../../shared/demo-pharmacies';
import { DemoAccess } from '../../shared/demo-access';
import { AccessMode, accessPath, workspaceAccess, WorkspaceRole } from '../../shared/workspace-access';

@Component({
  selector: 'app-access-page',
  imports: [RouterLink],
  templateUrl: './access-page.html',
})
export class AccessPage {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly demo = inject(DemoAccess);
  private readonly admin = inject(UserApi);

  protected readonly role = this.route.snapshot.data['role'] as WorkspaceRole;
  protected readonly mode = this.route.snapshot.data['mode'] as AccessMode;
  protected readonly workspace = workspaceAccess[this.role];
  protected readonly heading = this.mode === 'login' ? 'Connexion'
    : this.role === 'logistics' ? 'Demander un accès' : 'Créer un compte';
  protected readonly alternate = accessPath(this.role, this.mode === 'login' ? 'register' : 'login');
  protected readonly links = Object.values(workspaceAccess).map(workspace => ({
    ...workspace,
    url: accessPath(workspace.role, workspace.role === 'admin' ? 'login' : this.mode),
  }));

  protected readonly error = signal('');
  protected readonly pending = signal(false);
  protected readonly requested = signal(false);
  protected readonly pharmacies = demoPharmacies;

  protected async submit(event: SubmitEvent, form: HTMLFormElement): Promise<void> {
    event.preventDefault();
    if (this.pending()) return;
    this.error.set('');

    const fields = new FormData(form);
    const login = String(fields.get('login') ?? '').trim();
    const password = String(fields.get('password') ?? '');
    const registering = this.mode === 'register';
    const pharmacy = demoPharmacyById(String(fields.get('pharmacy') ?? ''));
    if (registering && this.role === 'pharmacist' && !pharmacy) {
      this.error.set('Sélectionnez la pharmacie à laquelle votre compte est rattaché.');
      return;
    }
    if (registering && fields.get('confirm') !== password) {
      this.error.set('Les deux mots de passe doivent être identiques.');
      return;
    }

    this.pending.set(true);
    try {
      if (this.role === 'admin') {
        await this.admin.connect(login, password);
      } else if (registering) {
        await this.demo.register(this.role, String(fields.get('name') ?? ''), login, password, pharmacy?.id);
        if (this.role === 'logistics') {
          form.reset();
          this.requested.set(true);
          return;
        }
      } else {
        await this.demo.login(this.role, login, password);
      }
      form.reset();
      const target = this.route.snapshot.queryParamMap.get('retour');
      const internal = target && /^\/[a-z]+(?:\/[a-z]+)?(?:[?#].*)?$/i.test(target);
      await this.router.navigateByUrl(this.role === 'admin' && internal ? target : this.workspace.home);
    } catch (error) {
      const status = error instanceof HttpErrorResponse ? error.status : undefined;
      this.error.set(status === 401 || status === 403 ? 'Identifiants incorrects ou compte inactif.'
        : status === 409 ? 'Un compte existe déjà pour cette adresse.'
        : status === 400 ? 'Vérifiez les informations du compte.'
        : 'Service utilisateurs indisponible. Vérifiez la passerelle et Eureka.');
    } finally {
      this.pending.set(false);
    }
  }
}

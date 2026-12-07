import { Component, OnInit, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { OidcAuthService } from '../auth/oidc-auth.service';

@Component({
  selector: 'app-supplier-callback',
  styleUrl: '../ui/supplier-ui.css',
  template: `
    @if (erreur(); as e) {
      <div class="message erreur" role="alert"><strong>Connexion impossible</strong>{{ e }}</div>
      <button type="button" (click)="auth.connecter()">Se reconnecter</button>
    } @else {
      <p class="chargement">Connexion en cours...</p>
    }
  `,
})
export class CallbackComponent implements OnInit {
  protected readonly auth = inject(OidcAuthService);
  private readonly router = inject(Router);
  protected readonly erreur = signal<string | null>(null);

  async ngOnInit(): Promise<void> {
    try {
      const retour = await this.auth.terminerConnexion(new URL(location.href));
      await this.router.navigateByUrl(retour, { replaceUrl: true });
    } catch (e) {
      this.erreur.set((e as Error).message);
    }
  }
}

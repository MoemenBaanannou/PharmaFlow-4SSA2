import { Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { OidcAuthService } from '../auth/oidc-auth.service';

@Component({
  selector: 'app-supplier-shell',
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  styleUrl: '../ui/supplier-ui.css',
  styles: `
    .entete { background: var(--pf-primaire); color: #fff; }
    .entete .contenu { max-width: 1100px; margin: 0 auto; padding: 0.75rem 1rem; display: flex; flex-wrap: wrap; gap: 0.75rem 1.5rem; align-items: center; }
    .marque { font-weight: 700; font-size: 1.1rem; }
    nav { display: flex; gap: 0.25rem; flex: 1; flex-wrap: wrap; }
    nav a { color: #d7efe9; text-decoration: none; padding: 0.35rem 0.7rem; border-radius: 6px; }
    nav a.actif, nav a:hover { background: rgba(255, 255, 255, 0.15); color: #fff; }
    .utilisateur { display: flex; gap: 0.75rem; align-items: center; font-size: 0.9rem; }
    .utilisateur button { background: transparent; border-color: #d7efe9; }
    main { max-width: 1100px; margin: 0 auto; padding: 1.25rem 1rem 3rem; background: var(--pf-fond); min-height: 60vh; }
  `,
  template: `
    <header class="entete">
      <div class="contenu">
        <span class="marque">PharmaFlow · Offres fournisseurs</span>
        @if (auth.connecte()) {
          <nav aria-label="Navigation Supplier">
            @if (auth.estFournisseur()) {
              <a routerLink="mes-offres" routerLinkActive="actif">Mes offres</a>
              <a routerLink="offres/nouvelle" routerLinkActive="actif">Nouvelle offre</a>
            }
            <a routerLink="catalogue" routerLinkActive="actif">Catalogue des offres</a>
          </nav>
          <div class="utilisateur">
            <span>{{ auth.nomUtilisateur() }} · {{ auth.rolesMetier().join(', ') }}</span>
            <button type="button" (click)="auth.deconnecter()">Se deconnecter</button>
          </div>
        }
      </div>
    </header>
    <main>
      <router-outlet />
    </main>
  `,
})
export class SupplierShellComponent {
  protected readonly auth = inject(OidcAuthService);
}

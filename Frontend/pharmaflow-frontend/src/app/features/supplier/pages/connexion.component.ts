import { Component, OnInit, inject } from '@angular/core';
import { OidcAuthService } from '../auth/oidc-auth.service';

/** Entree /supplier sans session : part vers Keycloak puis revient a /supplier (choix selon le role). */
@Component({
  selector: 'app-supplier-connexion',
  styleUrl: '../ui/supplier-ui.css',
  template: `<p class="chargement">Redirection vers la connexion PharmaFlow...</p>`,
})
export class ConnexionComponent implements OnInit {
  private readonly auth = inject(OidcAuthService);

  ngOnInit(): void {
    void this.auth.connecter('/supplier');
  }
}

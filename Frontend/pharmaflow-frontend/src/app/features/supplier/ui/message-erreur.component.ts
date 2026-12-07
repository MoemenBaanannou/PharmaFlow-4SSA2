import { Component, input, output } from '@angular/core';
import { ErreurAffichee } from '../api/erreurs';

@Component({
  selector: 'app-supplier-erreur',
  styleUrl: './supplier-ui.css',
  template: `
    @if (erreur(); as e) {
      <div class="message erreur" role="alert">
        <strong>{{ e.titre }}@if (e.statut > 0) { (HTTP {{ e.statut }}) }</strong>
        <span>{{ e.detail }}</span>
        @if (e.rechargerConseille) {
          <div class="actions" style="margin-top: 0.5rem">
            <button type="button" class="secondaire" (click)="recharger.emit()">Recharger les donnees</button>
          </div>
        }
      </div>
    }
  `,
})
export class MessageErreurComponent {
  readonly erreur = input<ErreurAffichee | null>(null);
  readonly recharger = output<void>();
}

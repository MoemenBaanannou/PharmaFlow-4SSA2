import { Component } from '@angular/core';

import { ServiceDashboard } from '../../shared/service-dashboard';
import { ClaimCases } from './claim-cases';
import { workspace } from './claims-returns.data';

@Component({
  selector: 'app-claims-returns-page',
  imports: [ClaimCases, ServiceDashboard],
  template: `
    <section class="main claim-review" aria-label="Traitement des réclamations de l’espace pharmacien"><app-claim-cases [review]="true" /></section>
    <app-service-dashboard [workspace]="workspace" />
  `,
  styles: '.claim-review { padding-bottom: 0; }',
})
export class ClaimsReturnsPage {
  protected readonly workspace = workspace;
}

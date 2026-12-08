import { Component, computed, inject, input, signal } from '@angular/core';

import { DemoPharmacyId, demoPharmacyName } from '../../shared/demo-pharmacies';
import { claimDecisions, ClaimDecision, claimStages, DeliveryClaim, DemoClaims, returnStages } from '../../shared/demo-claims';

@Component({
  selector: 'app-claim-cases',
  templateUrl: './claim-cases.html',
  styleUrl: './claim-cases.css',
})
export class ClaimCases {
  readonly review = input(false);
  readonly pharmacyId = input<DemoPharmacyId>();
  readonly initialClaimId = input<number>();
  private readonly demo = inject(DemoClaims);
  private readonly selectedId = signal<number | undefined>(undefined);

  protected readonly pharmacyName = demoPharmacyName;
  protected readonly claims = computed(() => this.demo.claims().filter(claim => this.review() || claim.pharmacyId === this.pharmacyId()));
  protected readonly stages = claimStages;
  protected readonly decisions = claimDecisions;
  protected readonly decisionOptions = Object.entries(claimDecisions);
  protected readonly returnStages = returnStages;
  protected readonly decisionError = signal('');
  protected readonly selected = computed<DeliveryClaim | undefined>(() => {
    const id = this.selectedId() ?? this.initialClaimId();
    return this.claims().find(claim => claim.id === id) ?? this.claims()[0];
  });

  protected index(claim: DeliveryClaim): number {
    return claimStages.findIndex(stage => stage.key === claim.status);
  }

  protected select(id: number, panel: HTMLElement): void {
    this.selectedId.set(id);
    this.decisionError.set('');
    panel.focus({ preventScroll: true });
    panel.scrollIntoView({ block: 'nearest' });
  }

  protected startReview(claim: DeliveryClaim): void {
    this.demo.startReview(claim.id);
  }

  protected decide(event: SubmitEvent, form: HTMLFormElement, claim: DeliveryClaim): void {
    event.preventDefault();
    const fields = new FormData(form);
    const saved = this.demo.decide(claim.id, String(fields.get('decision')) as ClaimDecision, String(fields.get('note') ?? ''));
    this.decisionError.set(saved ? '' : 'Choisissez une décision et saisissez un motif.');
  }
}

import { Component, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';

import { DemoClaims, returnStages } from '../../shared/demo-claims';
import { demoDriverById, demoDrivers } from '../../shared/demo-drivers';
import { InboxLink } from '../../shared/inbox-link';
import { demoPharmacyById, demoPharmacyName } from '../../shared/demo-pharmacies';
import { deliveryStageInfo, deliveryStages, formatPickupTime, logisticsTransitions, orderLines, PharmacyDemo, PharmacyRequest } from '../../shared/pharmacy-demo';
import { WorkspaceAccount } from '../../shared/workspace-account';

type Shipment = PharmacyRequest & { delivery: NonNullable<PharmacyRequest['delivery']> };
type Filter = 'unassigned' | 'all' | 'ready' | 'moving' | 'delivered';

const filters: { key: Filter; label: string }[] = [
  { key: 'all', label: 'Toutes' },
  { key: 'unassigned', label: 'À affecter' },
  { key: 'ready', label: 'À enlever' },
  { key: 'moving', label: 'En cours' },
  { key: 'delivered', label: 'À réceptionner' },
];

const normalize = (value: string): string => value.trim().toLowerCase().normalize('NFD').replace(/\p{Diacritic}/gu, '');

@Component({
  selector: 'app-logistics-workspace',
  imports: [RouterLink, InboxLink, WorkspaceAccount],
  templateUrl: './logistics.html',
})
export class LogisticsWorkspace {
  private readonly demo = inject(PharmacyDemo);
  private readonly claims = inject(DemoClaims);
  protected readonly returns = computed(() => this.claims.claims().filter(claim => claim.returnStage));
  protected readonly returnStages = returnStages;
  protected readonly lines = orderLines;
  protected readonly pickupTime = formatPickupTime;

  protected advanceReturn(id: number): void {
    this.claims.advanceReturn(id);
  }
  protected readonly roster = demoDrivers;
  protected readonly driverFor = demoDriverById;
  protected readonly assignment = signal<Shipment | undefined>(undefined);

  protected readonly pharmacyName = demoPharmacyName;
  protected readonly pharmacyFor = demoPharmacyById;
  protected readonly stageInfo = deliveryStageInfo;
  protected readonly stages = deliveryStages;
  protected readonly transitions = logisticsTransitions;
  protected readonly filters = filters;
  protected readonly filter = signal<Filter>('all');
  protected readonly search = signal('');
  protected readonly feedback = signal('');
  private readonly linkedOrderId = Number(inject(ActivatedRoute).snapshot.queryParamMap.get('livraison'));
  private readonly selectedId = signal<number | undefined>(undefined);

  private readonly shipments = computed(() =>
    this.demo.requests().filter((request): request is Shipment => request.delivery !== undefined && !request.delivery.cancelled),
  );

  protected readonly metrics = computed(() => {
    const shipments = this.shipments();
    return [
      { label: 'À affecter', icon: '◇', tone: 'ph-metric-amber', count: shipments.filter(row => row.delivery.stage === 'ready' && !row.delivery.driverId).length },
      { label: 'Pris en charge ou en transit', icon: '➜', tone: 'ph-metric-blue', count: shipments.filter(row => this.isMoving(row)).length },
      { label: 'En attente de réception', icon: '✓', tone: '', count: shipments.filter(row => row.delivery.stage === 'delivered').length },
    ];
  });

  protected readonly visible = computed(() => {
    const filter = this.filter();
    const term = normalize(this.search());
    return this.shipments().filter(shipment => {
      const matchesFilter = filter === 'all'
        || (filter === 'unassigned' && shipment.delivery.stage === 'ready' && !shipment.delivery.driverId)
        || (filter === 'moving' && this.isMoving(shipment))
        || shipment.delivery.stage === filter;
      return matchesFilter && normalize(`CMD-${shipment.delivery.id} ${shipment.medicine} ${this.pharmacyName(shipment.pharmacyId)}`).includes(term);
    });
  });

  protected readonly selected = computed<Shipment | undefined>(() =>
    this.visible().find(row => this.selectedId() === undefined
      ? row.delivery.id === this.linkedOrderId
      : row.id === this.selectedId()) ?? this.visible()[0],
  );

  protected select(id: number, panel: HTMLElement): void {
    this.selectedId.set(id);
    panel.focus({ preventScroll: true });
    panel.scrollIntoView({ block: 'nearest' });
  }

  protected openAssignment(shipment: Shipment, dialog: HTMLDialogElement): void {
    if (shipment.delivery.stage !== 'ready' || shipment.delivery.driverId) return;
    this.assignment.set(shipment);
    dialog.showModal();
  }

  protected assign(event: SubmitEvent, form: HTMLFormElement, dialog: HTMLDialogElement): void {
    event.preventDefault();
    const shipment = this.assignment();
    const driver = demoDriverById(String(new FormData(form).get('driver') ?? ''));
    if (!shipment || !driver || !this.demo.assignDriver(shipment.id, driver.id)) return;

    dialog.close();
    this.feedback.set(`CMD-${shipment.delivery.id} affectée à ${driver.name}.`);
  }

  protected advance(shipment: Shipment): void {
    const { stage, id } = shipment.delivery;
    const transition = this.transitions[stage];
    if (transition && this.demo.advanceShipment(shipment.id, stage)) {
      this.feedback.set(`CMD-${id} · ${this.stageInfo(transition.next).label}`);
    }
  }

  protected step(stage: Shipment['delivery']['stage']): number {
    return this.stages.findIndex(entry => entry.key === stage);
  }

  private isMoving(shipment: Shipment): boolean {
    return shipment.delivery.stage === 'picked-up' || shipment.delivery.stage === 'shipped';
  }
}

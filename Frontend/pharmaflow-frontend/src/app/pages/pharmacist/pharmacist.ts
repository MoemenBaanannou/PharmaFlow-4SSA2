import { afterNextRender, Component, computed, ElementRef, inject, Injector, signal, viewChild } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';

import { claimReasons, DemoClaims } from '../../shared/demo-claims';
import { CampaignPage } from '../campaign/campaign.page';
import { EmergencyWorkspace } from '../emergency/emergency-workspace';
import { ClaimCases } from '../claims-returns/claim-cases';
import { DemoAccess } from '../../shared/demo-access';
import { demoPharmacyName } from '../../shared/demo-pharmacies';
import { deliveryStageInfo, deliveryStages, formatDemoPrice, medicines, OrderLine, orderLines, PharmacyDemo, PharmacyRequest, Proposal } from '../../shared/pharmacy-demo';
import { pharmacyNavigation, pharmacyViews, PharmacyView } from './pharmacist.data';
import { StockLookup } from './stock-lookup/stock-lookup';

import { SupplierCatalog } from '../../shared/supplier-catalog-demo';
import { InboxLink } from '../../shared/inbox-link';
import { WorkspaceAccount } from '../../shared/workspace-account';

@Component({
  selector: 'app-pharmacist',
  imports: [CampaignPage, EmergencyWorkspace, ClaimCases, InboxLink, WorkspaceAccount, RouterLink, StockLookup],
  templateUrl: './pharmacist.html',
})
export class PharmacistPage {
  private readonly demo = inject(PharmacyDemo);
  private readonly claims = inject(DemoClaims);
  private readonly injector = inject(Injector);
  private readonly detailPanel = viewChild<ElementRef<HTMLElement>>('detailPanel');
  private readonly access = inject(DemoAccess);
  protected readonly liveUser = computed(() => this.access.profile('pharmacist'));
  protected readonly requestedMedicine = signal('');
  protected readonly urgentOrderRequestId = signal<number | undefined>(undefined);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  protected readonly campaignPage = this.route.snapshot.data['campaigns'] === true;
  protected readonly pharmacyId = computed(() => this.access.pharmacyId());
  protected readonly requests = computed(() => this.demo.requests().filter(request => request.pharmacyId === this.pharmacyId()));
  protected readonly urgentRequests = computed(() => this.requests().filter(request => !request.directOrder));
  private readonly params = this.route.snapshot.queryParamMap;
  private readonly requestLink = Number(this.params.get('livraison') ?? this.params.get('commande') ?? this.params.get('offres'));
  private readonly linkedRequest = this.requests().find(request => request.id === this.requestLink);
  protected readonly selectedId = signal(this.linkedRequest?.id ?? this.requests()[0]?.id);
  protected readonly claimSelection = signal(Number(this.params.get('reclamation')) || undefined);
  protected readonly claimDraft = signal<PharmacyRequest | undefined>(undefined);
  protected readonly claimError = signal('');
  protected readonly reasons = claimReasons;
  protected readonly view = signal<PharmacyView>(
    this.initialView(),
  );
  protected readonly navigation = pharmacyNavigation;
  protected readonly currentView = computed(() => pharmacyViews[this.view()]);
  protected readonly filter = signal<'all' | 'active' | 'received'>('all');
  protected readonly pharmacy = computed(() => demoPharmacyName(this.pharmacyId()));
  protected readonly price = formatDemoPrice;
  protected readonly medicines = medicines;
  protected readonly stages = deliveryStages;
  protected readonly lines = orderLines;
  protected readonly claimLimit = (line: OrderLine) => Math.max(line.quantity, line.received ?? 0);
  protected readonly total = (request: PharmacyRequest) =>
    orderLines(request).reduce((sum, line) => sum + line.quantity * line.unitPrice, 0);
  private readonly catalog = inject(SupplierCatalog);
  protected readonly orderOffers = computed(() => this.catalog.offers().filter(offer => offer.active && offer.quantity > 0));
  protected readonly orderDraft = signal([1]);
  private nextLine = 2;
  protected readonly orderError = signal('');
  protected readonly receiptDraft = signal<PharmacyRequest | undefined>(undefined);
  protected readonly receiptError = signal('');

  protected claimFor(requestId: number) {
    return this.claims.forRequest(requestId, this.pharmacyId());
  }

  protected readonly selected = computed<PharmacyRequest | undefined>(() => {
    const visible = this.visible();
    return visible.find(request => request.id === this.selectedId()) ?? visible[0];
  });
  protected readonly offersAvailable = computed(() => this.requests().filter(request => !request.delivery && request.proposals.length > 0).length);
  protected readonly deliveriesActive = computed(() => this.requests().filter(request => request.delivery && !request.delivery.cancelled && request.delivery.stage !== 'received').length);
  protected readonly visible = computed(() => {
    const filter = this.filter();
    const view = this.view();
    const requests = this.requests();

    if (view === 'suppliers') return requests.filter(request => !request.delivery);
    if (view === 'orders') return requests.filter(request => request.delivery);

    return requests.filter(request =>
      (view === 'deliveries' ? request.delivery && !request.delivery.cancelled : !request.directOrder)
      && (filter === 'all' || (request.delivery?.stage === 'received') === (filter === 'received')),
    );
  });

  protected readonly pendingReservation = (requestId: number) => this.demo.pendingReservation(requestId);
  protected readonly reservationIssue = signal<number | undefined>(undefined);

  protected status(request: PharmacyRequest): { label: string; tone: string } {
    if (request.delivery?.cancelled) return { label: 'Annulée', tone: 'gold' };
    if (request.delivery) {
      const stage = deliveryStageInfo(request.delivery.stage);
      return { label: stage.short, tone: stage.tone };
    }

    if (this.pendingReservation(request.id)) return { label: 'Réservation en attente', tone: 'gold' };

    return request.proposals.length
      ? { label: 'Offres reçues', tone: 'green' }
      : { label: 'En attente', tone: 'gold' };
  }

  private initialView(): PharmacyView {
    const target = this.router.currentNavigation()?.extras.info;
    if (typeof target === 'string' && Object.hasOwn(pharmacyViews, target)) return target as PharmacyView;
    if (this.claimSelection()) return 'claims';
    if (this.linkedRequest?.delivery) return this.params.has('livraison') ? 'deliveries' : 'orders';
    return this.linkedRequest ? 'suppliers' : 'overview';
  }

  protected openUrgentOrder(requestId: number): void {
    this.urgentOrderRequestId.set(requestId);
    this.changeView('orders');
  }

  protected changeView(view: PharmacyView, requestId = this.selected()?.id): void {
    if (this.campaignPage) {
      void this.router.navigateByUrl('/pharmacie', { info: view });
      return;
    }

    this.view.set(view);
    this.filter.set('all');

    if (requestId !== undefined) this.selectedId.set(requestId);
    window.scrollTo({ top: 0, behavior: 'instant' });
  }

  protected select(id: number, panel: HTMLElement): void {
    this.selectedId.set(id);
    panel.focus({ preventScroll: true });
    panel.scrollIntoView({ block: 'nearest' });
  }

  protected openOrder(dialog: HTMLDialogElement, form: HTMLFormElement): void {
    form.reset();
    this.orderDraft.set([this.nextLine++]);
    this.orderError.set('');
    dialog.showModal();
  }

  protected addOrderLine(): void {
    this.orderDraft.update(lines => [...lines, this.nextLine++]);
  }

  protected removeOrderLine(id: number): void {
    this.orderDraft.update(lines => lines.filter(line => line !== id));
  }

  protected createOrder(event: SubmitEvent, form: HTMLFormElement, dialog: HTMLDialogElement): void {
    event.preventDefault();
    const fields = new FormData(form);
    const id = this.demo.createOrder(this.pharmacyId(), this.orderDraft().map(line => ({
      offerId: Number(fields.get(`offer-${line}`)), quantity: Number(fields.get(`quantity-${line}`)),
    })));
    if (id === undefined) {
      this.orderError.set('Sélectionnez des offres différentes et des quantités disponibles.');
      return;
    }
    dialog.close();
    this.changeView('orders', id);
  }

  protected cancelOrder(request: PharmacyRequest, dialog: HTMLDialogElement): void {
    if (this.demo.cancelOrder(request.id, this.pharmacyId())) dialog.close();
  }

  protected openReceipt(request: PharmacyRequest, dialog: HTMLDialogElement): void {
    this.receiptDraft.set(request);
    this.receiptError.set('');
    dialog.showModal();
  }

  protected openRequest(dialog: HTMLDialogElement, form: HTMLFormElement, medicine = ''): void {
    if (this.liveUser()?.managed) {
      this.requestedMedicine.set(medicine);
      this.changeView('emergencies');
      return;
    }
    form.reset();
    const field = form.elements.namedItem('medicine');
    if (field instanceof HTMLSelectElement) field.value = medicine;
    dialog.showModal();
  }

  protected create(event: SubmitEvent, form: HTMLFormElement, dialog: HTMLDialogElement): void {
    event.preventDefault();
    const fields = new FormData(form);
    const medicine = String(fields.get('medicine') ?? '');
    const quantity = Number(fields.get('quantity'));
    if (!this.medicines.includes(medicine) || !Number.isSafeInteger(quantity) || quantity < 1) return;

    const id = this.demo.createRequest(this.pharmacyId(), medicine, quantity);
    dialog.close();
    if (this.view() === 'stock') this.changeView('emergencies', id);
    else {
      this.filter.set('all');
      this.selectedId.set(id);
    }

    afterNextRender(() => {
      const panel = this.detailPanel()?.nativeElement;
      if (panel) this.select(id, panel);
    }, { injector: this.injector });
  }

  protected openClaimForm(request: PharmacyRequest, dialog: HTMLDialogElement): void {
    if (request.delivery?.stage !== 'received' || this.claimFor(request.id)) return;

    this.claimError.set('');
    this.claimDraft.set(request);
    dialog.showModal();
  }

  protected submitClaim(event: SubmitEvent, form: HTMLFormElement, dialog: HTMLDialogElement): void {
    event.preventDefault();
    const request = this.claimDraft();
    if (!request) return;

    const fields = new FormData(form);
    const reason = String(fields.get('reason') ?? '');
    const details = String(fields.get('details') ?? '').trim();
    if (!details) {
      this.claimError.set('Décrivez le problème avant d’envoyer la réclamation.');
      return;
    }

    const affected = orderLines(request).map((_, index) => Number(fields.get(`affected-${index}`)));
    const claim = this.claims.submit(request.id, reason, details, affected);
    if (!claim) {
      this.claimError.set('Saisissez au moins une quantité concernée et vérifiez les informations de la livraison.');
      return;
    }

    dialog.close();
    this.showClaim(claim.id);
  }

  protected showClaim(id: number): void {
    this.claimSelection.set(id);
    this.changeView('claims');
  }

  protected simulateOffers(request: PharmacyRequest): void {
    this.demo.simulateOffers(request.id);
  }

  protected chooseOffer(request: PharmacyRequest, offer: Proposal): void {
    const result = this.demo.chooseOffer(request.id, offer);
    this.reservationIssue.set(result === 'unavailable' ? request.id : undefined);
    if (result === 'ordered') this.changeView('orders', request.id);
    if (result === 'reserved') this.changeView('suppliers', request.id);
  }

  protected confirmReceipt(event: SubmitEvent, form: HTMLFormElement, dialog: HTMLDialogElement): void {
    event.preventDefault();
    const request = this.receiptDraft();
    if (!request) return;
    const fields = new FormData(form);
    const received = orderLines(request).map((_, index) => Number(fields.get(`received-${index}`)));
    if (!this.demo.confirmReceipt(request.id, received)) {
      this.receiptError.set('Vérifiez les quantités effectivement réceptionnées.');
      return;
    }
    dialog.close();
  }

  protected currentStep(request: PharmacyRequest): number {
    return deliveryStages.findIndex(stage => stage.key === request.delivery?.stage);
  }
}

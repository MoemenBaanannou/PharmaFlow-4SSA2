import { Component, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';

import { DemoAccess } from '../../shared/demo-access';
import { EmergencyRequest } from '../emergency/emergency-api';
import { EmergencyWorkspace } from '../emergency/emergency-workspace';
import { demoPharmacyName } from '../../shared/demo-pharmacies';
import { deliveryStageInfo, demoPickupContact, demoSupplier, formatDemoPrice, formatPickupTime, medicines, orderLines, PharmacyDemo, PharmacyRequest, Proposal } from '../../shared/pharmacy-demo';
import { CatalogOffer, SupplierCatalog } from '../../shared/supplier-catalog-demo';
import { LiveSupplierCatalog } from './supplier-catalog';
import { SupplierReservations } from './supplier-reservations';
import { SupplierView, supplierViews } from './supplier-workspace.data';
import { InboxLink } from '../../shared/inbox-link';
import { WorkspaceAccount } from '../../shared/workspace-account';

@Component({
  selector: 'app-supplier-workspace',
  imports: [EmergencyWorkspace, LiveSupplierCatalog, InboxLink, WorkspaceAccount, RouterLink, SupplierReservations],
  templateUrl: './supplier-workspace.html',
})
export class SupplierWorkspace {
  private readonly demo = inject(PharmacyDemo);
  private readonly catalog = inject(SupplierCatalog);
  private readonly access = inject(DemoAccess);
  protected readonly liveUser = computed(() => this.access.profile('supplier'));
  protected readonly offerDraft = signal<EmergencyRequest | undefined>(undefined);

  protected readonly supplier = demoSupplier;
  protected readonly pharmacyName = demoPharmacyName;
  protected readonly price = formatDemoPrice;
  protected readonly shipmentStatus = deliveryStageInfo;
  protected readonly offerInUse = (offerId: number) => this.demo.offerInUse(offerId);
  protected readonly linkedReservations = (offerId: number) => this.demo.reservations().filter(row => row.catalogOfferId === offerId);
  protected readonly lines = orderLines;
  protected readonly canEditProposal = (request: PharmacyRequest) => this.demo.canEditProposal(request);
  protected readonly proposalEditor = signal<{ request: PharmacyRequest; proposal: Proposal } | undefined>(undefined);
  protected readonly proposalError = signal('');

  protected removeOffer(offer: CatalogOffer, dialog: HTMLDialogElement): void {
    if (this.offerInUse(offer.id)) return;
    this.offers.update(rows => rows.filter(row => row.id !== offer.id));
    dialog.close();
    this.feedback.set(`L’offre OFF-${offer.id} a été supprimée.`);
  }

  protected editProposal(request: PharmacyRequest, proposal: Proposal, dialog: HTMLDialogElement): void {
    if (!this.canEditProposal(request)) return;
    this.proposalEditor.set({ request, proposal });
    this.proposalError.set('');
    dialog.showModal();
  }

  protected saveProposal(event: SubmitEvent, form: HTMLFormElement, dialog: HTMLDialogElement): void {
    event.preventDefault();
    const current = this.proposalEditor();
    if (!current) return;
    const fields = new FormData(form);
    if (!this.demo.reviseProposal(current.request.id, {
      quantity: Number(fields.get('quantity')), unitPrice: Number(fields.get('price')),
      estimate: String(fields.get('estimate') ?? '').trim(),
    })) {
      this.proposalError.set('Vérifiez la quantité demandée, le stock disponible et les conditions de l’offre.');
      return;
    }
    dialog.close();
    this.feedback.set('La proposition a été modifiée.');
  }

  protected withdrawProposal(request: PharmacyRequest, dialog: HTMLDialogElement): void {
    if (!this.demo.reviseProposal(request.id)) return;
    dialog.close();
    this.feedback.set('La proposition a été retirée.');
  }

  protected showOrder(requestId: number): void {
    this.changeView('orders');
    this.selectedRequestId.set(requestId);
  }

  protected canMarkReady(request: PharmacyRequest): boolean {
    const delivery = request.delivery;
    return delivery?.stage === 'confirmed' && !delivery.cancelled && delivery.offer.supplier === this.supplier;
  }

  protected readonly pickupContact = demoPickupContact;
  protected readonly pickupTime = formatPickupTime;
  protected readonly pickupOrder = signal<PharmacyRequest | undefined>(undefined);
  protected readonly pickupError = signal('');

  protected openPickup(request: PharmacyRequest, dialog: HTMLDialogElement): void {
    if (!this.canMarkReady(request)) return;
    this.pickupOrder.set(request);
    this.pickupError.set('');
    dialog.showModal();
  }

  protected markReady(event: SubmitEvent, form: HTMLFormElement, dialog: HTMLDialogElement): void {
    event.preventDefault();
    const request = this.pickupOrder();
    if (!request) return;

    const fields = new FormData(form);
    if (!this.demo.markReady(request.id, {
      address: String(fields.get('address') ?? ''),
      contact: String(fields.get('contact') ?? ''),
      scheduledAt: String(fields.get('scheduledAt') ?? ''),
    })) {
      this.pickupError.set('Vérifiez les informations d’enlèvement et le statut de la commande.');
      return;
    }

    dialog.close();
    this.feedback.set('La commande est prête à enlever. Les informations sont visibles dans l’espace logistique.');
  }
  protected readonly medicines = medicines;
  protected readonly navigation = supplierViews;
  private readonly linkId = Number(inject(ActivatedRoute).snapshot.queryParamMap.get('demande'));
  private readonly linkedRequest = this.demo.requests().find(request => request.id === this.linkId);
  protected readonly view = signal<SupplierView>(this.linkedRequest?.delivery?.offer.supplier === demoSupplier ? 'orders'
    : this.linkedRequest && this.ownProposal(this.linkedRequest) ? 'proposals' : 'requests');
  protected readonly offers = this.catalog.offers;
  protected readonly editor = signal<{ offer?: CatalogOffer } | null>(null);
  protected readonly selectedRequestId = signal<number | undefined>(this.linkedRequest?.id);
  protected readonly selectedOfferId = signal<number | undefined>(undefined);
  protected readonly feedback = signal('');

  protected readonly openRequests = computed(() => this.demo.requests().filter(request => !request.delivery && !this.ownProposal(request)));
  protected readonly submitted = computed(() => this.demo.requests().filter(request => !request.directOrder && this.ownProposal(request)));
  protected readonly activeOffers = computed(() => this.offers().filter(offer => offer.active).length);
  protected readonly requests = computed(() => {
    if (this.view() === 'proposals') return this.submitted();
    if (this.view() === 'orders') return this.demo.requests().filter(row => row.delivery?.offer.supplier === demoSupplier);
    return this.openRequests();
  });
  protected readonly selectedRequest = computed<PharmacyRequest | undefined>(() => {
    const requests = this.requests();
    const selected = requests.find(request => request.id === this.selectedRequestId());
    const linkedClosed = this.view() === 'requests' && this.linkedRequest?.delivery
      && this.selectedRequestId() === this.linkId ? this.linkedRequest : undefined;
    return selected ?? linkedClosed ?? requests[0];
  });
  protected readonly selectedOffer = computed<CatalogOffer | undefined>(() =>
    this.offers().find(offer => offer.id === this.selectedOfferId()) ?? this.offers()[0],
  );
  protected readonly matchingOffers = computed(() => {
    const request = this.selectedRequest();
    return request ? this.offerOptions(request) : [];
  });

  protected changeView(view: SupplierView): void {
    this.feedback.set('');
    this.view.set(view);
    window.scrollTo({ top: 0, behavior: 'instant' });
  }

  protected prepareOffer(request: EmergencyRequest): void {
    this.offerDraft.set(request);
    this.changeView('catalog');
  }

  protected select(id: number, panel: HTMLElement): void {
    if (this.view() === 'catalog') this.selectedOfferId.set(id);
    else this.selectedRequestId.set(id);

    panel.focus({ preventScroll: true });
    panel.scrollIntoView({ block: 'nearest' });
  }

  protected ownProposal(request: PharmacyRequest) {
    return request.proposals.find(proposal => proposal.supplier === demoSupplier)
      ?? (request.delivery?.offer.supplier === demoSupplier ? request.delivery.offer : undefined);
  }

  protected proposalStatus(request: PharmacyRequest): { label: string; tone: string } {
    if (request.delivery?.cancelled) return { label: 'Commande annulée', tone: 'gold' };
    if (!request.delivery) return { label: 'Envoyée', tone: 'blue' };
    return request.delivery.offer.supplier === demoSupplier
      ? { label: 'Retenue', tone: 'green' }
      : { label: 'Non retenue', tone: 'gold' };
  }

  protected submit(request: PharmacyRequest, offer: CatalogOffer): void {
    if (!this.offerOptions(request).includes(offer)) return;

    const sent = this.demo.submitProposal(request.id, {
      supplier: demoSupplier,
      catalogOfferId: offer.id,
      quantity: request.quantity,
      unitPrice: offer.unitPrice,
      estimate: offer.estimate,
    });
    if (!sent) return;

    this.changeView('proposals');
    this.selectedRequestId.set(request.id);
    this.feedback.set(`Proposition envoyée pour URG-${request.id}.`);
  }

  protected openEditor(dialog: HTMLDialogElement, offer?: CatalogOffer): void {
    this.editor.set({ offer });
    dialog.showModal();
  }

  protected save(event: SubmitEvent, form: HTMLFormElement, dialog: HTMLDialogElement): void {
    event.preventDefault();
    const fields = new FormData(form);
    const medicine = String(fields.get('medicine') ?? '');
    const quantity = Number(fields.get('quantity'));
    const unitPrice = Number(fields.get('price'));
    const estimate = String(fields.get('estimate') ?? '').trim();
    if (!medicines.includes(medicine) || !Number.isSafeInteger(quantity) || quantity < 0
      || !Number.isFinite(unitPrice) || unitPrice < 0.001 || !estimate) return;

    const previous = this.editor()?.offer;
    if (previous && this.offerInUse(previous.id) && medicine !== previous.medicine) return;
    const id = previous?.id ?? this.catalog.nextId++;
    const offer = { id, medicine, quantity, unitPrice, estimate, active: previous?.active ?? true };
    this.offers.update(offers => previous
      ? offers.map(row => row.id === id ? offer : row)
      : [offer, ...offers]);
    this.selectedOfferId.set(id);
    dialog.close();
    this.feedback.set(previous ? `L’offre OFF-${id} a été modifiée.` : `L’offre OFF-${id} a été ajoutée.`);
  }

  protected toggleOffer(offer: CatalogOffer): void {
    this.offers.update(offers => offers.map(row => row.id === offer.id ? { ...row, active: !row.active } : row));
    this.feedback.set(offer.active ? 'L’offre est en pause.' : 'L’offre est de nouveau active.');
  }

  private offerOptions(request: PharmacyRequest): CatalogOffer[] {
    return this.catalog.eligibleOffers(request.medicine, request.quantity);
  }
}

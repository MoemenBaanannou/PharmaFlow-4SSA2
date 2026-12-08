import { inject, Injectable, signal } from '@angular/core';

import { DemoDriverId, demoDriverById } from './demo-drivers';
import { DemoInbox } from './demo-inbox';
import { defaultPharmacyId, DemoPharmacyId, demoPharmacyName } from './demo-pharmacies';
import { SupplierCatalog } from './supplier-catalog-demo';

export const demoSupplier = 'Médi Distribution';

export interface Proposal {
  supplier: string;
  quantity: number;
  unitPrice: number;
  estimate: string;
  catalogOfferId?: number;
}

export interface OfferReservation {
  id: number;
  requestId: number;
  pharmacyId: DemoPharmacyId;
  medicine: string;
  catalogOfferId: number;
  offer: Proposal;
  status: 'pending' | 'confirmed' | 'cancelled';
  date: string;
  orderId?: number;
}

export const deliveryStages = [
  { key: 'confirmed', label: 'Commande confirmée', short: 'Confirmée', tone: 'blue' },
  { key: 'ready', label: 'Prête à enlever', short: 'Prête à enlever', tone: 'gold' },
  { key: 'picked-up', label: 'Prise en charge', short: 'Prise en charge', tone: 'blue' },
  { key: 'shipped', label: 'En cours de livraison', short: 'En transit', tone: 'blue' },
  { key: 'delivered', label: 'Livrée à la pharmacie', short: 'Livrée', tone: 'gold' },
  { key: 'received', label: 'Livraison réceptionnée', short: 'Réceptionnée', tone: 'green' },
] as const;

export type DeliveryStage = typeof deliveryStages[number]['key'];

export const deliveryStageInfo = (stage: DeliveryStage) =>
  deliveryStages.find(entry => entry.key === stage)!;

export const logisticsTransitions: Partial<Record<DeliveryStage, { next: DeliveryStage; action: string }>> = {
  ready: { next: 'picked-up', action: 'Confirmer la prise en charge' },
  'picked-up': { next: 'shipped', action: 'Marquer en transit' },
  shipped: { next: 'delivered', action: 'Marquer comme livrée' },
};

export interface OrderLine {
  medicine: string;
  quantity: number;
  unitPrice: number;
  catalogOfferId?: number;
  received?: number;
}

export interface PickupDetails {
  address: string;
  contact: string;
  scheduledAt: string;
}

export const demoPickupContact = {
  address: 'Dépôt Médi Distribution, 18 rue des Ateliers, Charguia II, Tunis',
  contact: 'Quai expédition · expeditions@pharmflow.example',
};

const pickupDate = new Intl.DateTimeFormat('fr-TN', { dateStyle: 'medium', timeStyle: 'short' });

export const formatPickupTime = (scheduledAt: string): string => pickupDate.format(new Date(scheduledAt));

export interface PharmacyRequest {
  id: number;
  pharmacyId: DemoPharmacyId;
  medicine: string;
  quantity: number;
  date: string;
  proposals: Proposal[];
  directOrder?: boolean;
  delivery?: {
    id: number; stage: DeliveryStage; offer: Proposal; driverId?: DemoDriverId;
    lines?: OrderLine[]; cancelled?: boolean; pickup?: PickupDetails;
  };
}

export function orderLines(request: PharmacyRequest): OrderLine[] {
  const delivery = request.delivery;
  if (!delivery) return [];
  return delivery.lines ?? [{ ...delivery.offer, medicine: request.medicine }];
}

export const medicines = [
  'Amoxicilline 500 mg',
  'Insuline glargine',
  'Paracétamol 1 g',
  'Salbutamol 100 µg',
  'Ceftriaxone 1 g',
  'Oméprazole 20 mg',
];

export function sampleProposals(quantity: number, medicine: string): Proposal[] {
  const price = medicine === 'Insuline glargine' ? 24.9 : 8.5;
  return [
    { supplier: 'Santé Logistique', quantity, unitPrice: price, estimate: 'Sous 24 h' },
    { supplier: 'Pharma Nord', quantity, unitPrice: price + 0.8, estimate: 'Demain matin' },
  ];
}

const pendingParacetamol: Proposal = {
  supplier: demoSupplier, catalogOfferId: 401, quantity: 60, unitPrice: 4.25, estimate: 'Sous 24 h',
};
const confirmedCeftriaxone: Proposal = {
  supplier: demoSupplier, catalogOfferId: 404, quantity: 45, unitPrice: 10.5, estimate: 'Sous 24 h',
};
const cancelledAmoxicillin: Proposal = {
  supplier: demoSupplier, catalogOfferId: 402, quantity: 40, unitPrice: 8.5, estimate: 'Aujourd’hui',
};

const initialRequests: PharmacyRequest[] = [
  { id: 202, pharmacyId: defaultPharmacyId, medicine: 'Ceftriaxone 1 g', quantity: 45, date: '01 déc.', proposals: [], delivery: {
    id: 302, stage: 'ready', offer: confirmedCeftriaxone,
    pickup: { ...demoPickupContact, scheduledAt: '2026-12-01T15:00' },
  } },
  { id: 206, pharmacyId: defaultPharmacyId, medicine: 'Insuline glargine', quantity: 30, date: '01 déc.', proposals: [{ supplier: demoSupplier, catalogOfferId: 403, quantity: 30, unitPrice: 24.9, estimate: 'Sous 24 h' }, { supplier: 'Pharma Nord', quantity: 30, unitPrice: 25.7, estimate: 'Demain matin' }] },
  { id: 205, pharmacyId: defaultPharmacyId, medicine: 'Amoxicilline 500 mg', quantity: 120, date: '30 nov.', proposals: [], delivery: {
    id: 305, stage: 'shipped', driverId: 'amine', offer: { supplier: 'Médi Distribution', quantity: 120, unitPrice: 8.5, estimate: 'Aujourd’hui' },
  } },
  { id: 204, pharmacyId: defaultPharmacyId, medicine: 'Salbutamol 100 µg', quantity: 45, date: '29 nov.', proposals: [], delivery: {
    id: 304, stage: 'received', driverId: 'sarra', offer: { supplier: 'Santé Logistique', quantity: 45, unitPrice: 13.2, estimate: 'Sous 24 h' },
  } },
  { id: 203, pharmacyId: defaultPharmacyId, medicine: 'Paracétamol 1 g', quantity: 90, date: '29 nov.', proposals: [] },
  { id: 207, pharmacyId: 'ariana', medicine: 'Paracétamol 1 g', quantity: pendingParacetamol.quantity, date: '01 déc.', proposals: [pendingParacetamol] },
  { id: 208, pharmacyId: 'les-jasmins', medicine: 'Amoxicilline 500 mg', quantity: cancelledAmoxicillin.quantity, date: '30 nov.', proposals: [cancelledAmoxicillin] },
  { id: 201, pharmacyId: defaultPharmacyId, medicine: 'Ceftriaxone 1 g', quantity: 30, date: '28 nov.', proposals: [], delivery: {
    id: 293, stage: 'received', driverId: 'amine', offer: { supplier: 'Santé Logistique', quantity: 30, unitPrice: 10.5, estimate: 'Sous 24 h' },
  } },
  { id: 200, pharmacyId: defaultPharmacyId, medicine: 'Paracétamol 1 g', quantity: 50, date: '27 nov.', proposals: [], delivery: {
    id: 292, stage: 'received', driverId: 'sarra', offer: { supplier: 'Pharma Nord', quantity: 50, unitPrice: 4.25, estimate: 'Sous 24 h' },
  } },
  { id: 199, pharmacyId: defaultPharmacyId, medicine: 'Oméprazole 20 mg', quantity: 24, date: '26 nov.', proposals: [], delivery: {
    id: 291, stage: 'received', driverId: 'amine', offer: { supplier: 'Santé Logistique', quantity: 24, unitPrice: 5.25, estimate: 'Sous 24 h' },
  } },
  { id: 209, pharmacyId: defaultPharmacyId, medicine: 'Réapprovisionnement courant', quantity: 50, date: '01 déc.', proposals: [], directOrder: true, delivery: {
    id: 306, stage: 'delivered', driverId: 'amine',
    offer: { supplier: demoSupplier, quantity: 50, unitPrice: 4.25, estimate: 'Aujourd’hui' },
    lines: [
      { medicine: 'Paracétamol 1 g', quantity: 30, unitPrice: 4.25 },
      { medicine: 'Amoxicilline 500 mg', quantity: 20, unitPrice: 8.5 },
    ],
  } },
];

const initialReservations: OfferReservation[] = [
  {
    id: 503, requestId: 207, pharmacyId: 'ariana', medicine: 'Paracétamol 1 g', catalogOfferId: 401,
    offer: pendingParacetamol, status: 'pending', date: '01 déc.',
  },
  {
    id: 502, requestId: 202, pharmacyId: defaultPharmacyId, medicine: 'Ceftriaxone 1 g', catalogOfferId: 404,
    offer: confirmedCeftriaxone, status: 'confirmed', date: '01 déc.', orderId: 302,
  },
  {
    id: 501, requestId: 208, pharmacyId: 'les-jasmins', medicine: 'Amoxicilline 500 mg', catalogOfferId: 402,
    offer: cancelledAmoxicillin, status: 'cancelled', date: '30 nov.',
  },
];

const formatAmount = new Intl.NumberFormat('fr-TN', { minimumFractionDigits: 3, maximumFractionDigits: 3 });

export const formatDemoPrice = (value: number): string => formatAmount.format(value) + ' TND';

@Injectable({ providedIn: 'root' })
export class PharmacyDemo {
  private readonly catalog = inject(SupplierCatalog);
  private readonly inbox = inject(DemoInbox);
  private readonly state = signal(initialRequests);
  readonly requests = this.state.asReadonly();
  private nextRequest = 210;
  private nextOrder = 307;
  private nextReservation = 504;
  private readonly holds = signal(initialReservations);
  readonly reservations = this.holds.asReadonly();

  createRequest(pharmacyId: DemoPharmacyId, medicine: string, quantity: number): number {
    const id = this.nextRequest++;
    const date = new Intl.DateTimeFormat('fr-FR', { day: '2-digit', month: 'short' }).format(new Date());
    this.state.update(requests => [{ id, pharmacyId, medicine, quantity, date, proposals: [] }, ...requests]);

    if (this.catalog.eligibleOffers(medicine, quantity).length) {
      this.inbox.publish({
        role: 'supplier', kind: 'request', title: 'Nouvelle demande compatible', requestId: id,
        message: `${demoPharmacyName(pharmacyId)} recherche ${quantity} unités de ${medicine}.`,
      });
    }
    return id;
  }

  submitProposal(requestId: number, proposal: Proposal): boolean {
    const request = this.requests().find(row => row.id === requestId);
    if (!request || request.delivery || request.proposals.some(offer => offer.supplier === proposal.supplier)) return false;

    this.replaceRequest({ ...request, proposals: [...request.proposals, proposal] });
    this.inbox.publish({
      role: 'pharmacist', pharmacyId: request.pharmacyId, kind: 'proposal', title: 'Nouvelle proposition fournisseur', requestId,
      message: `${proposal.supplier} a répondu à votre demande URG-${requestId} pour ${request.medicine}.`,
    });
    return true;
  }

  canEditProposal(request: PharmacyRequest): boolean {
    return !request.delivery && !this.pendingReservation(request.id)
      && request.proposals.some(offer => offer.supplier === demoSupplier);
  }

  reviseProposal(requestId: number, changes?: Pick<Proposal, 'quantity' | 'unitPrice' | 'estimate'>): boolean {
    const request = this.requests().find(row => row.id === requestId);
    const previous = request?.proposals.find(offer => offer.supplier === demoSupplier);
    if (!request || !previous || !this.canEditProposal(request)) return false;
    if (changes && (!Number.isSafeInteger(changes.quantity) || changes.quantity < request.quantity ||
        !Number.isFinite(changes.unitPrice) || changes.unitPrice < 0.001 || !changes.estimate ||
        !this.catalog.eligibleOffers(request.medicine, changes.quantity).some(offer => offer.id === previous.catalogOfferId))) return false;

    const proposals = changes
      ? request.proposals.map(offer => offer === previous ? { ...previous, ...changes } : offer)
      : request.proposals.filter(offer => offer !== previous);
    this.replaceRequest({ ...request, proposals });
    const title = changes ? 'Proposition modifiée' : 'Proposition retirée';
    this.inbox.publish({
      role: 'pharmacist', pharmacyId: request.pharmacyId, kind: 'proposal', requestId, title,
      message: `${title} par ${demoSupplier} pour URG-${requestId}.`,
    });
    return true;
  }

  offerInUse(offerId: number): boolean {
    return this.reservations().some(reservation => {
      if (reservation.catalogOfferId !== offerId) return false;
      if (reservation.status === 'pending') return true;
      if (reservation.status !== 'confirmed') return false;
      const delivery = this.requests().find(request => request.id === reservation.requestId)?.delivery;
      return !!delivery && !delivery.cancelled && delivery.stage !== 'received';
    }) || this.requests().some(request => !request.delivery &&
      request.proposals.some(offer => offer.catalogOfferId === offerId));
  }

  simulateOffers(requestId: number): void {
    const request = this.requests().find(row => row.id === requestId);
    if (!request || request.delivery || request.proposals.length) return;

    this.replaceRequest({ ...request, proposals: sampleProposals(request.quantity, request.medicine) });
    this.inbox.publish({
      role: 'pharmacist', pharmacyId: request.pharmacyId, kind: 'proposal', title: 'Nouvelles propositions fournisseurs', requestId,
      message: `Deux offres de démonstration sont disponibles pour votre demande URG-${requestId}.`,
    });
  }

  chooseOffer(requestId: number, offer: Proposal): 'reserved' | 'ordered' | 'unavailable' {
    const request = this.requests().find(row => row.id === requestId);
    if (!request || request.delivery || this.pendingReservation(requestId) || !request.proposals.includes(offer)) return 'unavailable';

    const catalogOfferId = offer.catalogOfferId;
    if (catalogOfferId === undefined) {
      this.confirmOrder(request, offer);
      return 'ordered';
    }

    const available = this.catalog.eligibleOffers(request.medicine, offer.quantity).find(row => row.id === catalogOfferId);
    if (!available) return 'unavailable';

    this.catalog.offers.update(offers => offers.map(row =>
      row.id === catalogOfferId ? { ...row, quantity: row.quantity - offer.quantity } : row,
    ));
    const date = new Intl.DateTimeFormat('fr-FR', { day: '2-digit', month: 'short' }).format(new Date());
    this.holds.update(rows => [{
      id: this.nextReservation++, requestId, pharmacyId: request.pharmacyId, medicine: request.medicine,
      catalogOfferId, offer, status: 'pending', date,
    }, ...rows]);
    return 'reserved';
  }

  pendingReservation(requestId: number): OfferReservation | undefined {
    return this.reservations().find(row => row.requestId === requestId && row.status === 'pending');
  }

  resolveReservation(id: number, status: 'confirmed' | 'cancelled'): boolean {
    const reservation = this.reservations().find(row => row.id === id);
    if (!reservation || reservation.status !== 'pending') return false;

    const request = this.requests().find(row => row.id === reservation.requestId);
    if (!request || request.delivery) return false;

    let orderId: number | undefined;
    if (status === 'confirmed') {
      orderId = this.confirmOrder(request, reservation.offer);
    } else {
      this.catalog.offers.update(offers => offers.map(row => row.id === reservation.catalogOfferId
        ? { ...row, quantity: row.quantity + reservation.offer.quantity } : row));
      this.inbox.publish({
        role: 'pharmacist', pharmacyId: reservation.pharmacyId, kind: 'reservation', title: 'Réservation annulée',
        requestId: request.id, message: `La réservation RSV-${id} a été annulée. Vous pouvez choisir une autre offre pour URG-${request.id}.`,
      });
    }

    this.holds.update(rows => rows.map(row => row.id === id ? { ...row, status, orderId } : row));
    return true;
  }

  createOrder(pharmacyId: DemoPharmacyId, entries: { offerId: number; quantity: number }[]): number | undefined {
    if (!entries.length || new Set(entries.map(row => row.offerId)).size !== entries.length) return undefined;

    const lines: (OrderLine & { catalogOfferId: number })[] = [];
    for (const { offerId, quantity } of entries) {
      const offer = this.catalog.offers().find(row => row.id === offerId && row.active);
      if (!offer || !Number.isSafeInteger(quantity) || quantity < 1 || quantity > offer.quantity) return undefined;
      lines.push({ medicine: offer.medicine, quantity, unitPrice: offer.unitPrice, catalogOfferId: offer.id });
    }

    this.catalog.offers.update(offers => offers.map(offer => ({
      ...offer, quantity: offer.quantity - (lines.find(line => line.catalogOfferId === offer.id)?.quantity ?? 0),
    })));
    const id = this.nextRequest++;
    const date = new Intl.DateTimeFormat('fr-FR', { day: '2-digit', month: 'short' }).format(new Date());
    const quantity = lines.reduce((total, line) => total + line.quantity, 0);
    const title = lines.length === 1 ? lines[0].medicine : `${lines.length} médicaments`;
    const request: PharmacyRequest = { id, pharmacyId, medicine: title, quantity, date, proposals: [], directOrder: true };
    this.state.update(requests => [request, ...requests]);
    const orderId = this.confirmOrder(request, { supplier: demoSupplier, quantity, unitPrice: lines[0].unitPrice, estimate: 'Après préparation' }, lines);
    const reservations = lines.map((line): OfferReservation => ({
      id: this.nextReservation++, requestId: id, pharmacyId, medicine: line.medicine,
      catalogOfferId: line.catalogOfferId, offer: { supplier: demoSupplier, quantity: line.quantity, unitPrice: line.unitPrice, estimate: 'Après préparation' },
      status: 'confirmed', date, orderId,
    }));
    this.holds.update(rows => [...reservations.reverse(), ...rows]);
    return id;
  }

  cancelOrder(requestId: number, pharmacyId: DemoPharmacyId): boolean {
    const request = this.requests().find(row => row.id === requestId && row.pharmacyId === pharmacyId);
    const delivery = request?.delivery;
    if (!request || !delivery || delivery.stage !== 'confirmed' || delivery.cancelled) return false;

    const held = this.reservations().filter(row => row.orderId === delivery.id && row.status === 'confirmed');
    this.catalog.offers.update(offers => offers.map(offer => ({
      ...offer, quantity: offer.quantity + held.filter(row => row.catalogOfferId === offer.id)
        .reduce((total, row) => total + row.offer.quantity, 0),
    })));
    this.holds.update(rows => rows.map(row => held.includes(row)
      ? { ...row, status: 'cancelled', orderId: undefined } : row));
    this.replaceRequest({ ...request, delivery: { ...delivery, cancelled: true } });
    this.inbox.publish({
      role: 'pharmacist', pharmacyId, kind: 'order', requestId, title: 'Commande annulée',
      message: `La commande CMD-${delivery.id} a été annulée.`,
    });
    if (delivery.offer.supplier === demoSupplier) {
      this.inbox.publish({
        role: 'supplier', kind: 'order', requestId, title: 'Commande annulée',
        message: `La pharmacie a annulé la commande CMD-${delivery.id}.`,
      });
    }
    return true;
  }

  private confirmOrder(request: PharmacyRequest, offer: Proposal, lines?: OrderLine[]): number {
    const requestId = request.id;

    const id = this.nextOrder++;
    this.replaceRequest({ ...request, delivery: { id, stage: 'confirmed', offer, lines } });
    this.inbox.publish({
      role: 'pharmacist', pharmacyId: request.pharmacyId, kind: 'order', title: 'Commande confirmée', requestId,
      message: `La commande CMD-${id} pour ${request.medicine} a été confirmée auprès de ${offer.supplier}.`,
    });
    if (offer.supplier === demoSupplier) {
      this.inbox.publish({
        role: 'supplier', kind: 'order', title: request.directOrder ? 'Nouvelle commande à préparer' : 'Votre proposition a été retenue', requestId,
        message: `${demoPharmacyName(request.pharmacyId)} · CMD-${id}.`,
      });
    }
    return id;
  }

  markReady(requestId: number, pickup: PickupDetails): boolean {
    const request = this.requests().find(row => row.id === requestId);
    if (request?.delivery?.offer.supplier !== demoSupplier) return false;

    const address = pickup.address.trim();
    const contact = pickup.contact.trim();
    if (!address || !contact || !Number.isFinite(Date.parse(pickup.scheduledAt))) return false;

    return this.moveDelivery(requestId, 'confirmed', 'ready', {
      pickup: { address, contact, scheduledAt: pickup.scheduledAt },
    });
  }

  assignDriver(requestId: number, driver: string): boolean {
    const request = this.requests().find(row => row.id === requestId);
    const delivery = request?.delivery;
    const assignee = demoDriverById(driver);
    if (!request || !delivery || delivery.stage !== 'ready' || delivery.driverId || !assignee) return false;

    this.replaceRequest({ ...request, delivery: { ...delivery, driverId: assignee.id } });
    return true;
  }

  advanceShipment(requestId: number, stage: DeliveryStage): boolean {
    const transition = logisticsTransitions[stage];
    const shipment = this.requests().find(row => row.id === requestId)?.delivery;
    return !!transition && !!shipment?.driverId && this.moveDelivery(requestId, stage, transition.next);
  }

  confirmReceipt(requestId: number, received: number[]): boolean {
    const request = this.requests().find(row => row.id === requestId);
    if (!request || request.delivery?.stage !== 'delivered') return false;
    const lines = orderLines(request);
    if (received.length !== lines.length || received.some(quantity =>
      !Number.isSafeInteger(quantity) || quantity < 0)) return false;

    return this.moveDelivery(requestId, 'delivered', 'received', {
      lines: lines.map((line, index) => ({ ...line, received: received[index] })),
    });
  }

  private moveDelivery(
    requestId: number, from: DeliveryStage, to: DeliveryStage,
    details?: Pick<NonNullable<PharmacyRequest['delivery']>, 'lines' | 'pickup'>,
  ): boolean {
    const request = this.requests().find(row => row.id === requestId);
    const delivery = request?.delivery;
    if (!request || !delivery || delivery.cancelled || delivery.stage !== from) return false;

    this.replaceRequest({ ...request, delivery: { ...delivery, ...details, stage: to } });
    const orderId = delivery.id;
    this.inbox.publish({
      role: 'logistics', kind: 'delivery', requestId, orderId,
      title: to === 'ready' ? 'Livraison à affecter' : deliveryStageInfo(to).label,
      message: to === 'ready'
        ? `La commande CMD-${orderId} est prête à enlever pour ${demoPharmacyName(request.pharmacyId)}.`
        : `CMD-${orderId} · ${demoPharmacyName(request.pharmacyId)}.`,
    });
    const notification = this.deliveryUpdate(to, orderId);
    if (notification) {
      this.inbox.publish({
        role: 'pharmacist', pharmacyId: request.pharmacyId, kind: 'delivery', requestId, ...notification,
      });
    }
    return true;
  }

  private deliveryUpdate(stage: DeliveryStage, orderId: number): { title: string; message: string } | undefined {
    switch (stage) {
      case 'shipped':
        return { title: 'Livraison en cours', message: `La commande CMD-${orderId} est en cours de livraison.` };
      case 'delivered':
        return { title: 'Livraison déposée', message: `La commande CMD-${orderId} est arrivée. Confirmez la réception après vérification.` };
      case 'received':
        return { title: 'Livraison réceptionnée', message: `La réception de la commande CMD-${orderId} a été enregistrée.` };
      default:
        return undefined;
    }
  }

  private replaceRequest(request: PharmacyRequest): void {
    this.state.update(requests => requests.map(row => row.id === request.id ? request : row));
  }
}

import { inject, Injectable, signal } from '@angular/core';

import { DemoInbox } from './demo-inbox';
import { defaultPharmacyId, DemoPharmacyId } from './demo-pharmacies';
import { orderLines, PharmacyDemo } from './pharmacy-demo';

export const claimReasons = [
  { key: 'missing', label: 'Article manquant' },
  { key: 'damaged', label: 'Colis endommagé' },
  { key: 'quantity', label: 'Quantité incorrecte' },
] as const;

export const claimStages = [
  { key: 'submitted', label: 'Envoyée', tone: 'blue' },
  { key: 'reviewing', label: 'En cours', tone: 'gold' },
  { key: 'resolved', label: 'Résolue', tone: 'green' },
] as const;

export type ClaimStage = typeof claimStages[number];
type ClaimStatus = ClaimStage['key'];
export type ClaimDecision = 'replacement' | 'return' | 'rejected';
export const claimDecisions: Record<ClaimDecision, string> = {
  replacement: 'Remplacement ou correction',
  return: 'Retour autorisé',
  rejected: 'Réclamation rejetée',
};
export const returnStages = {
  authorized: 'À collecter',
  transit: 'En transit',
  received: 'Retour réceptionné',
} as const;

export interface DeliveryClaim {
  id: number;
  requestId: number;
  orderId: number;
  pharmacyId: DemoPharmacyId;
  lines: { medicine: string; quantity: number }[];
  decision?: { kind: ClaimDecision; note: string };
  returnStage?: keyof typeof returnStages;
  reason: string;
  details: string;
  status: ClaimStatus;
  date: string;
}

const initialClaims: DeliveryClaim[] = [
  {
    id: 708, requestId: 201, orderId: 293, pharmacyId: defaultPharmacyId, lines: [{ medicine: 'Ceftriaxone 1 g', quantity: 2 }],
    reason: 'Colis endommagé', details: 'Deux boîtes étaient écrasées à l’ouverture du colis.',
    status: 'submitted', date: '30 nov.',
  },
  {
    id: 707, requestId: 200, orderId: 292, pharmacyId: defaultPharmacyId, lines: [{ medicine: 'Paracétamol 1 g', quantity: 5 }],
    reason: 'Quantité incorrecte', details: '45 unités ont été comptées à la réception sur les 50 prévues au bon de livraison.',
    status: 'reviewing', date: '29 nov.',
  },
  {
    id: 706, requestId: 199, orderId: 291, pharmacyId: defaultPharmacyId, lines: [{ medicine: 'Oméprazole 20 mg', quantity: 1 }],
    reason: 'Article manquant', details: 'Une boîte manquait à la réception. La pharmacie a confirmé avoir reçu la boîte de remplacement.',
    status: 'resolved', date: '28 nov.', decision: { kind: 'replacement', note: 'Boîte de remplacement réceptionnée.' },
  },
];

const formatDate = new Intl.DateTimeFormat('fr-FR', { dateStyle: 'medium' });

@Injectable({ providedIn: 'root' })
export class DemoClaims {
  private readonly pharmacy = inject(PharmacyDemo);
  private readonly inbox = inject(DemoInbox);
  private readonly records = signal(initialClaims);
  readonly claims = this.records.asReadonly();
  private nextId = 709;

  forRequest(requestId: number, pharmacyId: DemoPharmacyId): DeliveryClaim | undefined {
    return this.claims().find(claim => claim.requestId === requestId && claim.pharmacyId === pharmacyId);
  }

  submit(requestId: number, reasonKey: string, details: string, affected: number[]): DeliveryClaim | undefined {
    const request = this.pharmacy.requests().find(row => row.id === requestId);
    const reason = claimReasons.find(option => option.key === reasonKey);
    const delivery = request?.delivery;
    const description = details.trim();
    if (!request || delivery?.stage !== 'received' || !reason || !description
      || description.length > 400 || this.forRequest(requestId, request.pharmacyId)) return undefined;

    const lines = orderLines(request);
    if (affected.length !== lines.length || !affected.some(quantity => quantity > 0) ||
        affected.some((quantity, index) => !Number.isSafeInteger(quantity) || quantity < 0 ||
          quantity > Math.max(lines[index].received ?? 0, lines[index].quantity))) return undefined;

    const claim: DeliveryClaim = {
      id: this.nextId++,
      requestId,
      orderId: delivery.id,
      pharmacyId: request.pharmacyId,
      lines: lines.map((line, index) => ({ medicine: line.medicine, quantity: affected[index] })).filter(line => line.quantity > 0),
      reason: reason.label,
      details: description,
      status: 'submitted',
      date: formatDate.format(new Date()),
    };
    this.records.update(claims => [claim, ...claims]);
    return claim;
  }

  startReview(id: number): void {
    const claim = this.claims().find(row => row.id === id && row.status === 'submitted');
    if (!claim) return;
    this.update({ ...claim, status: 'reviewing' }, 'Réclamation en cours', 'Le dossier est en cours de traitement.');
  }

  decide(id: number, kind: ClaimDecision, rawNote: string): boolean {
    const claim = this.claims().find(row => row.id === id && row.status === 'reviewing' && !row.decision);
    const note = rawNote.trim();
    if (!claim || !Object.hasOwn(claimDecisions, kind) || !note || note.length > 400) return false;

    this.update({
      ...claim, decision: { kind, note },
      status: kind === 'return' ? 'reviewing' : 'resolved',
      returnStage: kind === 'return' ? 'authorized' : undefined,
    }, 'Décision sur la réclamation', claimDecisions[kind] + ' · ' + note);
    return true;
  }

  advanceReturn(id: number): void {
    const claim = this.claims().find(row => row.id === id);
    if (!claim || !claim.returnStage || claim.returnStage === 'received') return;
    const stage = claim.returnStage === 'authorized' ? 'transit' : 'received';
    this.update({ ...claim, returnStage: stage, status: stage === 'received' ? 'resolved' : 'reviewing' },
      returnStages[stage], `Le retour de la commande CMD-${claim.orderId} a été mis à jour.`);
  }

  private update(claim: DeliveryClaim, title: string, message: string): void {
    this.records.update(rows => rows.map(row => row.id === claim.id ? claim : row));
    this.inbox.publish({
      role: 'pharmacist', pharmacyId: claim.pharmacyId, kind: 'claim', title,
      requestId: claim.requestId, claimId: claim.id, message: `REC-${claim.id} · ${message}`,
    });
  }
}

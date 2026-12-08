import { Injectable, signal } from '@angular/core';

export interface CatalogOffer {
  id: number;
  medicine: string;
  quantity: number;
  unitPrice: number;
  estimate: string;
  active: boolean;
}

export const initialCatalog: CatalogOffer[] = [
  // The 60 units held by RSV-503 are excluded from available stock.
  { id: 401, medicine: 'Paracétamol 1 g', quantity: 200, unitPrice: 4.25, estimate: 'Sous 24 h', active: true },
  { id: 402, medicine: 'Amoxicilline 500 mg', quantity: 280, unitPrice: 8.5, estimate: 'Aujourd’hui', active: true },
  { id: 403, medicine: 'Insuline glargine', quantity: 75, unitPrice: 24.9, estimate: 'Sous 24 h', active: true },
  { id: 404, medicine: 'Ceftriaxone 1 g', quantity: 90, unitPrice: 10.5, estimate: 'Sous 48 h', active: true },
  { id: 405, medicine: 'Oméprazole 20 mg', quantity: 100, unitPrice: 5.25, estimate: 'Sous 48 h', active: false },
];

@Injectable({ providedIn: 'root' })
export class SupplierCatalog {
  readonly offers = signal(initialCatalog);
  nextId = Math.max(...initialCatalog.map(offer => offer.id)) + 1;

  eligibleOffers(medicine: string, quantity: number): CatalogOffer[] {
    return this.offers().filter(offer => offer.active && offer.medicine === medicine && offer.quantity >= quantity);
  }
}

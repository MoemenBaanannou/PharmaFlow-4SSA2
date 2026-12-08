import { Injectable, signal } from '@angular/core';

import { DemoPharmacyId, defaultPharmacyId } from '../../../shared/demo-pharmacies';
import { demoStock } from './stock-lookup.data';

export interface InventoryLot {
  code: string;
  quantity: number;
  expiresOn: string;
}

export interface InventoryItem {
  medicine: string;
  threshold: number;
  lots: InventoryLot[];
}

export const stockDate = (date: Date): string =>
  `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`;

function initialInventory(): Record<DemoPharmacyId, InventoryItem[]> {
  const ids = Object.keys(demoStock) as DemoPharmacyId[];
  const reference = demoStock[defaultPharmacyId];
  return Object.fromEntries(ids.map(id => [id, reference.map(medicine => {
    const stock = demoStock[id].find(item => item.medicine === medicine.medicine);
    return {
      medicine: medicine.medicine, threshold: stock?.threshold ?? medicine.threshold,
      lots: (stock?.lots ?? []).map(lot => {
        const date = new Date();
        date.setDate(date.getDate() + lot.expiresInDays);
        return { code: lot.code, quantity: lot.quantity, expiresOn: stockDate(date) };
      }),
    };
  })])) as Record<DemoPharmacyId, InventoryItem[]>;
}

@Injectable({ providedIn: 'root' })
export class InventoryDemo {
  private readonly state = signal(initialInventory());
  readonly items = this.state.asReadonly();

  saveLot(pharmacyId: DemoPharmacyId, medicine: string, lot: InventoryLot, previousCode?: string): boolean {
    const items = this.items()[pharmacyId];
    const item = items.find(row => row.medicine === medicine);
    if (!item || !lot.code || !Number.isSafeInteger(lot.quantity) || lot.quantity < 0 ||
        stockDate(new Date(lot.expiresOn + 'T00:00')) !== lot.expiresOn) return false;
    const previous = item.lots.find(row => row.code === previousCode);
    if ((previousCode && !previous) || items.some(row => row.lots.some(entry => entry !== previous && entry.code === lot.code))) return false;

    const lots = previous ? item.lots.map(entry => entry === previous ? lot : entry) : [...item.lots, lot];
    this.state.update(data => ({ ...data, [pharmacyId]: items.map(row => row === item ? { ...row, lots } : row) }));
    return true;
  }

  removeLot(pharmacyId: DemoPharmacyId, medicine: string, code: string): void {
    this.state.update(data => ({
      ...data,
      [pharmacyId]: data[pharmacyId].map(row => row.medicine === medicine
        ? { ...row, lots: row.lots.filter(lot => lot.code !== code) } : row),
    }));
  }
}

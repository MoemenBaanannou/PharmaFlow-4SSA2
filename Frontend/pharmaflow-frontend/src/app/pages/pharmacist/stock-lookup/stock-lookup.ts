import { Component, computed, inject, input, output, signal } from '@angular/core';

import { pharmacyViews } from '../pharmacist.data';
import { DemoPharmacyId } from '../../../shared/demo-pharmacies';
import { InventoryDemo, InventoryItem, InventoryLot, stockDate } from './inventory-demo';

const normalize = (value: string): string => value.trim().toLowerCase().normalize('NFD').replace(/\p{Diacritic}/gu, '');
const formatDate = new Intl.DateTimeFormat('fr-FR', { dateStyle: 'medium' });

const stockRows = (items: InventoryItem[]) => items.map(item => {
  const today = stockDate(new Date());
  const soon = new Date();
  soon.setDate(soon.getDate() + 30);
  const quantity = item.lots.reduce((sum, lot) => lot.expiresOn < today ? sum : sum + lot.quantity, 0);
  return {
    ...item,
    quantity,
    status: quantity === 0 ? 'empty' as const : quantity <= item.threshold ? 'low' as const : 'available' as const,
    lots: item.lots.map(lot => ({
      ...lot, expiry: formatDate.format(new Date(lot.expiresOn + 'T00:00')),
      expired: lot.expiresOn < today, expiring: lot.expiresOn <= stockDate(soon),
    })),
  };
});

const statuses = {
  available: { label: 'Disponible', tone: 'green' },
  low: { label: 'Stock bas', tone: 'gold' },
  empty: { label: 'Rupture', tone: 'red' },
} as const;

type Filter = 'all' | keyof typeof statuses;

@Component({
  selector: 'app-stock-lookup',
  templateUrl: './stock-lookup.html',
  styleUrl: './stock-lookup.css',
})
export class StockLookup {
  readonly pharmacyId = input.required<DemoPharmacyId>();
  readonly requestMedicine = output<string>();
  private readonly inventory = inject(InventoryDemo);
  private readonly stocks = computed(() => stockRows(this.inventory.items()[this.pharmacyId()]));
  protected readonly lotDraft = signal<{ medicine: string; lot?: InventoryLot; remove: boolean } | undefined>(undefined);
  protected readonly lotError = signal('');

  protected readonly section = pharmacyViews.stock;
  protected readonly statuses = statuses;
  protected readonly filters: { key: Filter; label: string }[] = [
    { key: 'all', label: 'Tous' },
    { key: 'low', label: 'Stock bas' },
    { key: 'empty', label: 'Rupture' },
  ];
  protected readonly search = signal('');
  protected readonly filter = signal<Filter>('all');
  private readonly selectedMedicine = signal('');
  protected readonly visible = computed(() => {
    const term = normalize(this.search());
    return this.stocks().filter(stock =>
      (this.filter() === 'all' || stock.status === this.filter()) && normalize(stock.medicine).includes(term),
    );
  });
  protected readonly selected = computed<ReturnType<typeof stockRows>[number] | undefined>(() =>
    this.visible().find(stock => stock.medicine === this.selectedMedicine()) ?? this.visible()[0],
  );

  protected openLot(medicine: string, dialog: HTMLDialogElement, lot?: InventoryLot, remove = false): void {
    this.lotDraft.set({ medicine, lot, remove });
    this.lotError.set('');
    dialog.showModal();
  }

  protected saveLot(event: SubmitEvent, form: HTMLFormElement, dialog: HTMLDialogElement): void {
    event.preventDefault();
    const draft = this.lotDraft();
    if (!draft) return;
    const fields = new FormData(form);
    if (!this.inventory.saveLot(this.pharmacyId(), draft.medicine, {
      code: String(fields.get('code') ?? '').trim().toUpperCase(),
      quantity: Number(fields.get('quantity')), expiresOn: String(fields.get('expiry') ?? ''),
    }, draft.lot?.code)) {
      this.lotError.set('Vérifiez la quantité, la date et l’unicité du numéro de lot.');
      return;
    }
    dialog.close();
  }

  protected removeLot(dialog: HTMLDialogElement): void {
    const draft = this.lotDraft();
    if (!draft?.lot) return;
    this.inventory.removeLot(this.pharmacyId(), draft.medicine, draft.lot.code);
    dialog.close();
  }

  protected select(medicine: string, details: HTMLElement): void {
    this.selectedMedicine.set(medicine);
    details.focus({ preventScroll: true });
    details.scrollIntoView({ block: 'nearest' });
  }
}

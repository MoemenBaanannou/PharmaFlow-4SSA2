import { Component, computed, inject, output, signal } from '@angular/core';

import { demoPharmacyName } from '../../shared/demo-pharmacies';
import { formatDemoPrice, OfferReservation, PharmacyDemo } from '../../shared/pharmacy-demo';

@Component({
  selector: 'app-supplier-reservations',
  templateUrl: './supplier-reservations.html',
})
export class SupplierReservations {
  readonly openOrder = output<number>();
  private readonly demo = inject(PharmacyDemo);
  private readonly selectedId = signal<number | undefined>(undefined);
  protected readonly reservations = this.demo.reservations;
  protected readonly selected = computed<OfferReservation | undefined>(() =>
    this.reservations().find(row => row.id === this.selectedId()) ?? this.reservations()[0],
  );
  protected readonly pharmacyName = demoPharmacyName;
  protected readonly price = formatDemoPrice;
  protected readonly statuses = {
    pending: { label: 'En attente', tone: 'gold' },
    confirmed: { label: 'Confirmée', tone: 'green' },
    cancelled: { label: 'Annulée', tone: 'blue' },
  };
  protected readonly feedback = signal('');

  protected select(id: number, panel: HTMLElement): void {
    this.selectedId.set(id);
    panel.focus({ preventScroll: true });
    panel.scrollIntoView({ block: 'nearest' });
  }

  protected resolve(reservation: OfferReservation, status: 'confirmed' | 'cancelled'): void {
    if (!this.demo.resolveReservation(reservation.id, status)) return;

    this.feedback.set(status === 'confirmed'
      ? `RSV-${reservation.id} confirmée. La commande a été créée.`
      : `RSV-${reservation.id} annulée. La quantité est de nouveau disponible.`);
  }
}

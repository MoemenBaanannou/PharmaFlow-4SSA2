import { DecimalPipe } from '@angular/common';
import { HttpClient, HttpErrorResponse, httpResource } from '@angular/common/http';
import { Component, computed, inject, input, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

interface SupplierOffer {
  offreId: number;
  medicamentId: number;
  fournisseurUserId: number;
  quantiteDisponible: number;
  prixUnitaire: number;
  active: boolean;
}

type OfferEditor = { kind: 'save'; offer?: SupplierOffer } | { kind: 'delete'; offer: SupplierOffer };

const offerPath = '/api/suppliers/offers';

@Component({
  selector: 'app-live-supplier-catalog',
  imports: [DecimalPipe],
  templateUrl: './supplier-catalog.html',
})
export class LiveSupplierCatalog {
  readonly supplierId = input.required<number>();
  readonly draft = input<{ medicamentId: number; quantite: number }>();

  private readonly http = inject(HttpClient);
  protected readonly catalog = httpResource<SupplierOffer[]>(() => ({
    url: offerPath + '/catalog',
    params: { fournisseurUserId: this.supplierId() },
  }));
  protected readonly selectedId = signal<number | undefined>(undefined);
  protected readonly editor = signal<OfferEditor | undefined>(undefined);
  protected readonly feedback = signal('');
  protected readonly error = signal('');
  protected readonly pending = signal(false);
  protected readonly selected = computed<SupplierOffer | undefined>(() => {
    const offers = this.catalog.hasValue() ? this.catalog.value() : [];
    return offers.find(offer => offer.offreId === this.selectedId()) ?? offers[0];
  });

  protected open(dialog: HTMLDialogElement, editor: OfferEditor): void {
    this.error.set('');
    this.feedback.set('');
    this.editor.set(editor);
    dialog.showModal();
  }

  protected async save(event: SubmitEvent, form: HTMLFormElement, dialog: HTMLDialogElement): Promise<void> {
    event.preventDefault();
    const editor = this.editor();
    if (!editor || this.pending()) return;

    await this.mutate(async () => {
      if (editor.kind === 'delete') {
        await firstValueFrom(this.http.delete<void>(offerPath + '/' + editor.offer.offreId));
        this.catalog.update(items => (items ?? []).filter(offer => offer.offreId !== editor.offer.offreId));
        this.feedback.set('Offre supprimée.');
      } else {
        const data = new FormData(form);
        const details = {
          quantiteDisponible: Number(data.get('quantity')),
          prixUnitaire: Number(data.get('price')),
        };
        const saved = await firstValueFrom(editor.offer
          ? this.http.put<SupplierOffer>(offerPath + '/' + editor.offer.offreId, details)
          : this.http.post<SupplierOffer>(offerPath, {
              ...details, medicamentId: Number(data.get('medicine')), fournisseurUserId: this.supplierId(),
            }));
        this.catalog.update(items => editor.offer ? (items ?? []).map(offer => offer.offreId === saved.offreId ? saved : offer)
          : [...(items ?? []), saved]);
        this.selectedId.set(saved.offreId);
        this.feedback.set(editor.offer ? 'Offre mise à jour.' : 'Offre enregistrée.');
      }
      dialog.close();
    });
  }

  protected async toggle(offer: SupplierOffer): Promise<void> {
    await this.mutate(async () => {
      const updated = await firstValueFrom(this.http.patch<SupplierOffer>(
        offerPath + '/' + offer.offreId + '/status', { active: !offer.active },
      ));
      this.catalog.update(items => (items ?? []).map(item => item.offreId === updated.offreId ? updated : item));
      this.feedback.set(updated.active ? 'Offre réactivée.' : 'Offre mise en pause.');
    });
  }

  private async mutate(action: () => Promise<void>): Promise<void> {
    if (this.pending()) return;
    this.pending.set(true);
    this.error.set('');
    this.feedback.set('');
    try {
      await action();
    } catch (error) {
      if (error instanceof HttpErrorResponse && error.status === 404) {
        this.error.set('Cette offre a été retirée. Actualisez le catalogue.');
      } else if (error instanceof HttpErrorResponse && error.status === 400) {
        this.error.set('Vérifiez l’identifiant, la quantité et le prix saisis.');
      } else {
        this.error.set('Impossible d’enregistrer cette modification. Vérifiez le service Fournisseurs, puis réessayez.');
      }
    } finally {
      this.pending.set(false);
    }
  }
}

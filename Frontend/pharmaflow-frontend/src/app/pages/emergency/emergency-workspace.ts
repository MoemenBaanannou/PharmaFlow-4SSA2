import { DatePipe, DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, input, output, signal } from '@angular/core';

import { AvailableOffer, EmergencyApi, EmergencyProposal, EmergencyRequest } from './emergency-api';

type View = 'admin' | 'pharmacist' | 'received' | 'orders' | 'supplier' | 'submitted';
type Editor =
  | { kind: 'request'; request?: EmergencyRequest }
  | { kind: 'accept'; proposal: EmergencyProposal }
  | { kind: 'send'; request: EmergencyRequest; offer: AvailableOffer }
  | { kind: 'proposal'; proposal: EmergencyProposal }
  | { kind: 'deleteRequest'; request: EmergencyRequest }
  | { kind: 'deleteProposal'; proposal: EmergencyProposal };

@Component({
  selector: 'app-emergency-workspace',
  imports: [DatePipe, DecimalPipe],
  templateUrl: './emergency-workspace.html',
  styleUrl: './emergency-workspace.css',
})
export class EmergencyWorkspace {
  readonly view = input.required<View>();
  readonly userId = input<number>();
  readonly requestedMedicine = input('');
  readonly offerRequested = output<EmergencyRequest>();
  readonly orderOpened = output<number>();
  readonly initialRequestId = input<number>();
  private readonly api = inject(EmergencyApi);

  protected readonly pharmacist = computed(() => this.view() === 'pharmacist' || this.view() === 'received' || this.view() === 'orders');
  protected readonly supplier = computed(() => this.view() === 'supplier' || this.view() === 'submitted');
  protected readonly canManage = computed(() => this.view() === 'pharmacist' || this.view() === 'admin');
  protected readonly requests = this.api.requests(() => this.pharmacist() ? this.userId() : undefined);
  protected readonly history = this.api.supplierProposals(() => this.supplier() ? this.userId() : undefined);
  protected readonly search = signal('');
  protected readonly status = signal('all');
  protected readonly selectedId = signal<number | undefined>(undefined);
  protected readonly editor = signal<Editor | undefined>(undefined);
  protected readonly pending = signal(false);
  protected readonly feedback = signal('');
  protected readonly actionError = signal('');

  protected readonly ownProposals = computed(() => this.history.hasValue() ? this.history.value() : []);
  protected readonly visible = computed(() => {
    const requests = this.requests.hasValue() ? this.requests.value() : [];
    const proposed = new Set(this.ownProposals().map(proposal => proposal.demandeUrgenteId));
    const search = this.search().trim().toLowerCase();
    return requests.filter(request => {
      if (this.pharmacist() && request.pharmacienUserId !== this.userId()) return false;
      if (this.view() === 'orders' && request.commandeId == null) return false;
      if (this.view() === 'supplier' && (!this.isOpen(request) || proposed.has(request.id))) return false;
      if (this.view() === 'submitted' && !proposed.has(request.id)) return false;
      if (this.status() !== 'all' && request.statut !== this.status()) return false;
      return ('URG-' + request.id + (request.commandeId == null ? '' : ' CMD-' + request.commandeId) + ' Médicament #' + request.medicamentId).toLowerCase().includes(search);
    }).reverse();
  });

  protected readonly selected = computed<EmergencyRequest | undefined>(() =>
    this.visible().find(request => request.id === (this.selectedId() ?? this.initialRequestId())) ?? this.visible()[0]);

  protected readonly received = this.api.proposals(() => this.supplier() ? undefined : this.selected()?.id);
  protected readonly displayedProposals = computed(() => {
    const proposals = this.received.hasValue() ? this.received.value() : [];
    return this.view() === 'orders'
      ? proposals.filter(proposal => proposal.id === this.selected()?.propositionRetenueId)
      : proposals;
  });
  private readonly offerRequestId = signal<number | undefined>(undefined);
  protected readonly offers = this.api.offers(() => {
    const request = this.selected();
    if (!request || !this.isOpen(request)) return undefined;
    return this.view() === 'supplier' || this.offerRequestId() === request.id ? request.id : undefined;
  });
  protected readonly compatibleOffers = computed(() => {
    const offers = this.offers.hasValue() ? this.offers.value() : [];
    return this.supplier() ? offers.filter(offer => offer.fournisseurUserId === this.userId()) : offers;
  });

  protected isOpen(request: EmergencyRequest): boolean {
    return request.statut === 'OUVERTE' && request.propositionRetenueId == null && request.commandeId == null;
  }

  protected canAccept(request: EmergencyRequest, proposal: EmergencyProposal): boolean {
    return this.pharmacist() && request.statut === 'OUVERTE' && request.commandeId == null
      && proposal.quantiteProposee >= request.quantite
      && (request.propositionRetenueId == null || request.propositionRetenueId === proposal.id);
  }

  protected refresh(): void {
    this.requests.reload();
    this.history.reload();
    this.received.reload();
    this.offers.reload();
  }

  protected open(dialog: HTMLDialogElement, editor: Editor): void {
    this.actionError.set('');
    this.feedback.set('');
    this.editor.set(editor);
    dialog.showModal();
  }

  protected checkOffers(id: number): void {
    if (this.offerRequestId() === id) this.offers.reload();
    else this.offerRequestId.set(id);
  }

  protected async save(event: SubmitEvent, form: HTMLFormElement, dialog: HTMLDialogElement): Promise<void> {
    event.preventDefault();
    const editor = this.editor();
    if (!editor || this.pending()) return;
    const data = new FormData(form);
    const quantity = Number(data.get('quantity'));
    this.pending.set(true);
    this.actionError.set('');

    try {
      switch (editor.kind) {
        case 'request': {
          const id = editor.request?.id;
          const request = await this.api.saveRequest({
            medicamentId: Number(data.get('medicine')), quantite: quantity,
          }, this.userId() ?? Number(data.get('pharmacist')), id);
          this.requests.update(items => id === undefined ? [...(items ?? []), request]
            : (items ?? []).map(item => item.id === id ? request : item));
          this.selectedId.set(request.id);
          this.offers.reload();
          this.feedback.set(id === undefined ? 'Demande créée.' : 'Demande mise à jour.');
          break;
        }
        case 'accept': {
          const request = await this.api.acceptProposal(editor.proposal);
          this.requests.update(items => (items ?? []).map(item => item.id === request.id ? request : item));
          this.feedback.set('Commande CMD-' + request.commandeId + ' créée.');
          break;
        }
        case 'send': {
          const userId = this.userId();
          if (userId === undefined) return;
          const proposal = await this.api.sendProposal(editor.request.id, userId, {
            quantiteProposee: quantity, prixUnitaire: editor.offer.prixUnitaire,
          });
          this.history.update(items => [...(items ?? []), proposal]);
          this.feedback.set('Proposition envoyée.');
          break;
        }
        case 'proposal': {
          const result = await this.api.updateProposal(editor.proposal, {
            quantiteProposee: quantity, prixUnitaire: Number(data.get('price')),
          });
          this.history.update(items => (items ?? []).map(proposal => proposal.id === result.id ? result : proposal));
          this.feedback.set('Proposition mise à jour.');
          break;
        }
        case 'deleteRequest':
          await this.api.removeRequest(editor.request.id);
          this.requests.update(items => (items ?? []).filter(request => request.id !== editor.request.id));
          this.feedback.set('Demande supprimée.');
          break;
        case 'deleteProposal':
          await this.api.removeProposal(editor.proposal);
          this.history.update(items => (items ?? []).filter(proposal => proposal.id !== editor.proposal.id));
          this.feedback.set('Proposition retirée.');
          break;
      }
      dialog.close();
    } catch (error) {
      const status = error instanceof HttpErrorResponse ? error.status : undefined;
      if (editor.kind === 'accept') {
        this.requests.reload();
        this.received.reload();
      }
      this.actionError.set(status === 401
        ? 'Reconnectez-vous pour accepter la proposition.'
        : editor.kind === 'accept' && (status === 502 || status === 503)
          ? 'La commande n’a pas pu être confirmée. Réessayez avec la même proposition.'
        : status === 409
        ? 'La demande n’est plus ouverte ou l’offre a changé. Actualisez la liste.'
        : status === 404 ? 'Cet élément est introuvable. Actualisez la liste.'
        : status === 400 ? 'Vérifiez les identifiants, la quantité et le prix saisis.'
        : 'Enregistrement impossible. Réessayez.');
    } finally {
      this.pending.set(false);
    }
  }
}

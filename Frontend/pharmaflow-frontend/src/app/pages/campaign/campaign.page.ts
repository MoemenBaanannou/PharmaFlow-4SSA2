import { Component, computed, inject, input, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { DemoAccess } from '../../shared/demo-access';
import { demoPharmacyName } from '../../shared/demo-pharmacies';
import { CampaignDemo } from './campaign-demo';
import { Campaign, campaignDate, campaignKinds, CampaignKind, Registration } from './campaign.data';

@Component({
  selector: 'app-campaign-page',
  imports: [RouterLink],
  templateUrl: './campaign-management.html',
})
export class CampaignPage {
  protected readonly demo = inject(CampaignDemo);
  private readonly access = inject(DemoAccess);
  readonly pharmacyMode = input(false);
  protected readonly organizer = computed(() => demoPharmacyName(this.access.pharmacyId()));
  protected readonly kinds = campaignKinds;
  protected readonly kindOptions = Object.entries(campaignKinds);
  protected readonly date = campaignDate;
  protected readonly eventDate = (value: string) => new Date(value);
  protected readonly editing = signal<Campaign | undefined>(undefined);
  protected readonly cancelling = signal<Campaign | undefined>(undefined);
  protected readonly error = signal('');
  protected readonly participant = signal<{ record: Registration; remove: boolean } | undefined>(undefined);
  protected readonly participantError = signal('');

  protected openParticipant(record: Registration, dialog: HTMLDialogElement, remove = false): void {
    this.participant.set({ record, remove });
    this.participantError.set('');
    dialog.showModal();
  }

  protected saveParticipant(event: SubmitEvent, form: HTMLFormElement, dialog: HTMLDialogElement): void {
    event.preventDefault();
    const record = this.participant()?.record;
    if (!record) return;
    const fields = new FormData(form);
    const result = this.demo.register(record.eventId, String(fields.get('name') ?? ''), String(fields.get('email') ?? ''), record.email);
    if (result !== 'registered') {
      this.participantError.set(result === 'duplicate' ? 'Cette adresse est déjà inscrite.' : 'Vérifiez le nom et l’adresse e-mail.');
      return;
    }
    this.feedback.set('Inscription mise à jour.');
    dialog.close();
  }

  protected cancelParticipant(dialog: HTMLDialogElement): void {
    const record = this.participant()?.record;
    if (!record) return;
    this.demo.cancelRegistration(record.eventId, record.email);
    this.feedback.set('Inscription annulée. La place est de nouveau disponible.');
    dialog.close();
  }
  protected readonly feedback = signal('');
  protected readonly events = computed(() => this.demo.campaigns()
    .filter(event => !this.pharmacyMode() || event.organizer === this.organizer())
    .sort((first, second) => first.startsAt.localeCompare(second.startsAt)));

  protected openEditor(dialog: HTMLDialogElement, form: HTMLFormElement, event?: Campaign): void {
    form.reset();
    this.editing.set(event);
    this.error.set('');
    dialog.showModal();
  }

  protected save(event: SubmitEvent, form: HTMLFormElement, dialog: HTMLDialogElement): void {
    event.preventDefault();
    const fields = new FormData(form);
    const value = (key: string) => String(fields.get(key) ?? '').trim();
    const saved = this.demo.save({
      title: value('title'), kind: value('kind') as CampaignKind,
      organizer: this.pharmacyMode() ? this.organizer() : value('organizer'),
      startsAt: value('startsAt'), location: value('location'),
      capacity: Number(value('capacity')), description: value('description'),
    }, this.editing()?.id);
    if (!saved) {
      this.error.set('Vérifiez les champs, choisissez une date future et prévoyez au moins une place par personne déjà inscrite.');
      return;
    }

    this.feedback.set(this.editing() ? 'Événement mis à jour.' : 'Événement publié sur la page publique.');
    dialog.close();
  }

  protected cancel(dialog: HTMLDialogElement): void {
    const event = this.cancelling();
    if (!event) return;
    this.demo.cancel(event.id);
    this.feedback.set('Événement annulé.');
    dialog.close();
  }
}

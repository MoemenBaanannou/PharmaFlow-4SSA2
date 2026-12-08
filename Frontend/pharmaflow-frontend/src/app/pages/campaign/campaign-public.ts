import { Component, computed, inject, signal } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';

import { CampaignDemo } from './campaign-demo';
import { campaignDate, campaignDay, campaignKinds, campaignMonth } from './campaign.data';

@Component({
  selector: 'app-campaign-public',
  imports: [RouterLink],
  templateUrl: './campaign-public.html',
})
export class CampaignPublic {
  protected readonly demo = inject(CampaignDemo);
  private readonly id = inject(ActivatedRoute).snapshot.paramMap.get('id');
  protected readonly detail = this.id !== null;
  protected readonly event = computed(() => this.demo.campaigns().find(row => row.id === Number(this.id)));
  protected readonly upcoming = computed(() => this.demo.campaigns().filter(event => this.demo.isUpcoming(event))
    .sort((first, second) => first.startsAt.localeCompare(second.startsAt)));
  protected readonly kinds = campaignKinds;
  protected readonly date = campaignDate;
  protected readonly eventDate = (value: string) => new Date(value);
  protected readonly day = campaignDay;
  protected readonly month = campaignMonth;
  protected readonly confirmation = signal(false);
  protected readonly error = signal('');

  protected register(event: SubmitEvent, form: HTMLFormElement, eventId: number): void {
    event.preventDefault();
    const fields = new FormData(form);
    const result = this.demo.register(eventId, String(fields.get('name') ?? ''), String(fields.get('email') ?? ''));
    this.confirmation.set(result === 'registered');
    this.error.set({
      registered: '',
      duplicate: 'Cette adresse e-mail est déjà inscrite à cet événement.',
      closed: 'Les inscriptions sont closes ou toutes les places ont été prises.',
      invalid: 'Indiquez votre nom et une adresse e-mail valide.',
    }[result]);
  }
}

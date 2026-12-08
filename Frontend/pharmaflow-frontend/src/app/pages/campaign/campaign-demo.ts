import { Injectable, signal } from '@angular/core';

import { Campaign, CampaignDetails, Registration, sampleCampaigns } from './campaign.data';

@Injectable({ providedIn: 'root' })
export class CampaignDemo {
  private readonly events = signal(sampleCampaigns);
  private readonly registrations = signal<Registration[]>([
    { eventId: 601, name: 'Meriem Exemple', email: 'meriem@example.org' },
  ]);
  private nextId = 604;
  readonly campaigns = this.events.asReadonly();

  participants(eventId: number): Registration[] {
    return this.registrations().filter(entry => entry.eventId === eventId);
  }

  remaining(event: Campaign): number {
    return event.capacity - this.participants(event.id).length;
  }

  isUpcoming(event: Campaign): boolean {
    return !event.cancelled && new Date(event.startsAt).getTime() > Date.now();
  }

  save(details: CampaignDetails, editingId?: number): boolean {
    const original = this.campaigns().find(event => event.id === editingId);
    if (editingId !== undefined && (!original || !this.isUpcoming(original))) return false;
    if (!details.title || !details.organizer || !details.location || !details.description ||
        !(new Date(details.startsAt).getTime() > Date.now()) ||
        !Number.isSafeInteger(details.capacity) || details.capacity < 1 ||
        (original && details.capacity < this.participants(original.id).length)) return false;

    const event: Campaign = { ...details, id: original?.id ?? this.nextId++, cancelled: false };
    this.events.update(events => original ? events.map(row => row.id === event.id ? event : row) : [...events, event]);
    return true;
  }

  cancel(id: number): void {
    this.events.update(events => events.map(event =>
      event.id === id && this.isUpcoming(event) ? { ...event, cancelled: true } : event,
    ));
  }

  register(eventId: number, rawName: string, rawEmail: string, previousEmail?: string): 'registered' | 'duplicate' | 'closed' | 'invalid' {
    const event = this.campaigns().find(row => row.id === eventId);
    const email = rawEmail.trim().toLowerCase();
    const name = rawName.trim();
    if (!name || name.length > 80 || email.length > 160 || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) return 'invalid';
    if (!event) return 'closed';
    const participants = this.participants(eventId);
    if (participants.some(entry => entry.email === email && entry.email !== previousEmail)) return 'duplicate';
    if (previousEmail !== undefined) {
      const previous = participants.find(entry => entry.email === previousEmail);
      if (!previous) return 'invalid';
      this.registrations.update(entries => entries.map(entry => entry === previous ? { eventId, name, email } : entry));
      return 'registered';
    }
    if (!this.isUpcoming(event) || this.remaining(event) === 0) return 'closed';

    this.registrations.update(entries => [...entries, { eventId, name, email }]);
    return 'registered';
  }

  cancelRegistration(eventId: number, email: string): void {
    this.registrations.update(entries => entries.filter(entry => entry.eventId !== eventId || entry.email !== email));
  }
}

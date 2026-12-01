import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { CampaignService } from '../../services/campaign.service';
import { CampaignEvent, Evaluation, Registration } from '../../models/campaign.model';

@Component({
  selector: 'app-event-detail',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  template: `
    <div class="detail-container">
      @if (event()) {
        <div class="top-bar">
          <a [routerLink]="['/campaigns', event()!.campaignId]" class="btn btn-outline btn-sm">← Retour à la campagne</a>
          <span class="badge" [ngClass]="'badge-' + (event()!.status || 'scheduled').toLowerCase()">
            {{ event()!.status }}
          </span>
        </div>

        <div class="card event-hero">
          <img src="/images/event-cover.jpg" alt="Événement" class="event-hero-img">
          <div class="event-hero-body">
          <h2>{{ event()!.title }}</h2>
          <p class="desc">{{ event()!.description }}</p>
          <div class="meta-row">
            <span>📅 {{ event()!.eventDate }}</span>
            <span>⏰ {{ event()!.startTime }} - {{ event()!.endTime }}</span>
            <span>📍 {{ event()!.location }}</span>
            <span>👥 {{ event()!.currentParticipants || 0 }} / {{ event()!.maxParticipants }}</span>
          </div>
          </div>
        </div>

        <div class="two-cols">
          <div class="card">
            <h3>Inscriptions</h3>
            <form [formGroup]="regForm" (ngSubmit)="register()" class="inline-form">
              <input type="text" class="form-control" formControlName="participantId" placeholder="ID Participant (ex: user-101)">
              <button type="submit" class="btn btn-primary btn-sm" [disabled]="regForm.invalid">Inscrire</button>
            </form>

            @if (registrations().length === 0) {
              <p class="empty-msg">Aucune inscription pour le moment.</p>
            } @else {
              <table class="data-table">
                <thead>
                  <tr>
                    <th>Participant</th>
                    <th>Statut</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  @for (reg of registrations(); track reg.id) {
                    <tr>
                      <td>{{ reg.participantId }}</td>
                      <td>
                        <span class="badge" [ngClass]="'badge-' + (reg.status || 'pending').toLowerCase()">
                          {{ reg.status }}
                        </span>
                      </td>
                      <td class="actions-cell">
                        @if (reg.status === 'PENDING') {
                          <button class="btn btn-success btn-sm" (click)="confirmReg(reg.id!)">Confirmer</button>
                        }
                        @if (reg.status === 'CONFIRMED') {
                          <button class="btn btn-secondary btn-sm" (click)="attendReg(reg.id!)">Présent</button>
                        }
                        @if (reg.status !== 'CANCELLED') {
                          <button class="btn btn-danger btn-sm" (click)="cancelReg(reg.id!)">Annuler</button>
                        }
                      </td>
                    </tr>
                  }
                </tbody>
              </table>
            }
          </div>

          <div class="card">
            <div class="eval-header">
              <h3>Évaluations</h3>
              <span class="avg-badge">⭐ {{ averageRating() }} / 5</span>
            </div>

            <form [formGroup]="evalForm" (ngSubmit)="submitEval()" class="eval-form">
              <div class="form-row">
                <input type="text" class="form-control" formControlName="participantId" placeholder="ID Participant">
                <select class="form-control" formControlName="rating">
                  <option [value]="5">5 ⭐</option>
                  <option [value]="4">4 ⭐</option>
                  <option [value]="3">3 ⭐</option>
                  <option [value]="2">2 ⭐</option>
                  <option [value]="1">1 ⭐</option>
                </select>
              </div>
              <input type="text" class="form-control" formControlName="comment" placeholder="Commentaire...">
              <button type="submit" class="btn btn-primary btn-sm" [disabled]="evalForm.invalid">Envoyer l'avis</button>
            </form>

            @if (evaluations().length === 0) {
              <p class="empty-msg">Aucune évaluation pour le moment.</p>
            } @else {
              <div class="eval-list">
                @for (ev of evaluations(); track ev.id) {
                  <div class="eval-item">
                    <div class="eval-top">
                      <strong>{{ ev.participantId }}</strong>
                      <span>⭐ {{ ev.rating }}/5</span>
                    </div>
                    @if (ev.comment) {
                      <p>{{ ev.comment }}</p>
                    }
                  </div>
                }
              </div>
            }
          </div>
        </div>
      }
    </div>
  `,
  styles: [`
    .detail-container { display: flex; flex-direction: column; gap: 1.5rem; }
    .top-bar { display: flex; justify-content: space-between; align-items: center; }
    .event-hero { padding: 0; overflow: hidden; }
    .event-hero-img { width: 100%; height: 200px; object-fit: cover; display: block; }
    .event-hero-body { padding: 1.5rem; }
    .desc { color: #475569; margin: 0.5rem 0 1rem; }
    .meta-row { display: flex; flex-wrap: wrap; gap: 1.5rem; font-size: 0.88rem; color: #334155; }
    .two-cols { display: grid; grid-template-columns: 1fr 1fr; gap: 1.25rem; }
    .inline-form { display: flex; gap: 0.5rem; margin: 1rem 0; }
    .data-table { width: 100%; border-collapse: collapse; font-size: 0.86rem; }
    .data-table th, .data-table td { text-align: left; padding: 0.6rem 0.4rem; border-bottom: 1px solid #f1f5f9; }
    .actions-cell { display: flex; gap: 0.35rem; flex-wrap: wrap; }
    .eval-header { display: flex; justify-content: space-between; align-items: center; }
    .avg-badge { background: #fef3c7; color: #92400e; padding: 0.25rem 0.7rem; border-radius: 9999px; font-weight: 700; font-size: 0.85rem; }
    .eval-form { display: flex; flex-direction: column; gap: 0.5rem; margin: 1rem 0; }
    .form-row { display: grid; grid-template-columns: 2fr 1fr; gap: 0.5rem; }
    .eval-list { display: flex; flex-direction: column; gap: 0.75rem; }
    .eval-item { padding: 0.75rem; background: #f8fafc; border-radius: 8px; }
    .eval-top { display: flex; justify-content: space-between; font-size: 0.85rem; margin-bottom: 0.25rem; }
    .empty-msg { color: #64748b; font-size: 0.88rem; }
    @media (max-width: 900px) { .two-cols { grid-template-columns: 1fr; } }
  `]
})
export class EventDetailComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly fb = inject(FormBuilder);
  private readonly campaignService = inject(CampaignService);

  event = signal<CampaignEvent | null>(null);
  registrations = signal<Registration[]>([]);
  evaluations = signal<Evaluation[]>([]);
  averageRating = signal<number>(0);
  private eventId = '';

  regForm = this.fb.nonNullable.group({
    participantId: ['', Validators.required]
  });

  evalForm = this.fb.nonNullable.group({
    participantId: ['', Validators.required],
    rating: [5, [Validators.required, Validators.min(1), Validators.max(5)]],
    comment: ['']
  });

  ngOnInit(): void {
    this.eventId = this.route.snapshot.paramMap.get('id') || '';
    if (this.eventId) {
      this.loadAll();
    }
  }

  loadAll(): void {
    this.campaignService.getEventById(this.eventId).subscribe(e => this.event.set(e));
    this.campaignService.getRegistrationsByEvent(this.eventId).subscribe(r => this.registrations.set(r));
    this.campaignService.getEvaluationsByEvent(this.eventId).subscribe(ev => this.evaluations.set(ev));
    this.campaignService.getAverageRating(this.eventId).subscribe(res => this.averageRating.set(res.averageRating));
  }

  register(): void {
    if (this.regForm.invalid) return;
    this.campaignService.registerParticipant({
      eventId: this.eventId,
      participantId: this.regForm.getRawValue().participantId
    }).subscribe(() => {
      this.regForm.reset();
      this.loadAll();
    });
  }

  confirmReg(id: string): void {
    this.campaignService.confirmRegistration(id).subscribe(() => this.loadAll());
  }

  attendReg(id: string): void {
    this.campaignService.markAttended(id).subscribe(() => this.loadAll());
  }

  cancelReg(id: string): void {
    this.campaignService.cancelRegistration(id).subscribe(() => this.loadAll());
  }

  submitEval(): void {
    if (this.evalForm.invalid) return;
    const val = this.evalForm.getRawValue();
    this.campaignService.submitEvaluation({
      eventId: this.eventId,
      participantId: val.participantId,
      rating: Number(val.rating),
      comment: val.comment
    }).subscribe(() => {
      this.evalForm.reset({ participantId: '', rating: 5, comment: '' });
      this.loadAll();
    });
  }
}

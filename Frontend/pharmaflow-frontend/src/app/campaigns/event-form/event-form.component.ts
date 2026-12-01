import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { CampaignService } from '../../services/campaign.service';

@Component({
  selector: 'app-event-form',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  template: `
    <div class="form-container card">
      <div class="form-header">
        <h2>Nouvel événement</h2>
        <a [routerLink]="['/campaigns', campaignId]" class="btn btn-outline btn-sm">Retour</a>
      </div>

      @if (errorMessage()) {
        <div class="alert-error">{{ errorMessage() }}</div>
      }

      <form [formGroup]="form" (ngSubmit)="onSubmit()">
        <div class="form-group">
          <label for="title">Titre de l'événement *</label>
          <input id="title" type="text" class="form-control" formControlName="title" placeholder="Ex: Atelier de dépistage">
        </div>

        <div class="form-group">
          <label for="location">Lieu *</label>
          <input id="location" type="text" class="form-control" formControlName="location" placeholder="Ex: Pharmacie Centrale Tunis">
        </div>

        <div class="form-row">
          <div class="form-group">
            <label for="eventDate">Date *</label>
            <input id="eventDate" type="date" class="form-control" formControlName="eventDate">
          </div>

          <div class="form-group">
            <label for="maxParticipants">Capacité max *</label>
            <input id="maxParticipants" type="number" class="form-control" formControlName="maxParticipants" min="1">
          </div>
        </div>

        <div class="form-row">
          <div class="form-group">
            <label for="startTime">Heure de début *</label>
            <input id="startTime" type="time" class="form-control" formControlName="startTime">
          </div>

          <div class="form-group">
            <label for="endTime">Heure de fin *</label>
            <input id="endTime" type="time" class="form-control" formControlName="endTime">
          </div>
        </div>

        <div class="form-group">
          <label for="description">Description</label>
          <textarea id="description" rows="3" class="form-control" formControlName="description"></textarea>
        </div>

        <div class="form-actions">
          <a [routerLink]="['/campaigns', campaignId]" class="btn btn-outline">Annuler</a>
          <button type="submit" class="btn btn-primary" [disabled]="form.invalid || submitting()">
            {{ submitting() ? 'Création...' : 'Créer l\'événement' }}
          </button>
        </div>
      </form>
    </div>
  `,
  styles: [`
    .form-container { max-width: 680px; margin: 0 auto; }
    .form-header { display: flex; justify-content: space-between; align-items: center; margin-bottom: 1.5rem; padding-bottom: 1rem; border-bottom: 1px solid #e2e8f0; }
    .form-row { display: grid; grid-template-columns: 1fr 1fr; gap: 1rem; }
    .form-actions { display: flex; justify-content: flex-end; gap: 0.75rem; margin-top: 1.5rem; }
    .alert-error { background: #fef2f2; border: 1px solid #fecaca; color: #991b1b; padding: 0.75rem; border-radius: 8px; margin-bottom: 1rem; }
  `]
})
export class EventFormComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly campaignService = inject(CampaignService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);

  campaignId = '';
  submitting = signal<boolean>(false);
  errorMessage = signal<string | null>(null);

  today = new Date().toISOString().split('T')[0];

  form = this.fb.nonNullable.group({
    title: ['', [Validators.required, Validators.minLength(3)]],
    location: ['', [Validators.required, Validators.minLength(3)]],
    eventDate: ['', Validators.required],
    startTime: ['09:00', Validators.required],
    endTime: ['12:00', Validators.required],
    maxParticipants: [30, [Validators.required, Validators.min(1), Validators.max(10000)]],
    description: ['']
  });

  ngOnInit(): void {
    this.campaignId = this.route.snapshot.paramMap.get('id') || '';
  }

  onSubmit(): void {
    if (this.form.invalid) return;
    this.submitting.set(true);
    this.errorMessage.set(null);

    const payload = {
      ...this.form.getRawValue(),
      campaignId: this.campaignId
    };

    this.campaignService.createEvent(payload).subscribe({
      next: () => {
        this.submitting.set(false);
        this.router.navigate(['/campaigns', this.campaignId]);
      },
      error: (err) => {
        this.submitting.set(false);
        this.errorMessage.set(err?.error?.message || 'Erreur lors de la création de l\'événement.');
      }
    });
  }
}

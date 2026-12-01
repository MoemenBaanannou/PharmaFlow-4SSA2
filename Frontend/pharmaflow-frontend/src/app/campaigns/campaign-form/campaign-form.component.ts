import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { CampaignService } from '../../services/campaign.service';

function dateRangeValidator(group: AbstractControl): ValidationErrors | null {
  const start = group.get('startDate')?.value;
  const end = group.get('endDate')?.value;
  if (start && end && end < start) {
    return { dateRangeInvalid: true };
  }
  return null;
}

@Component({
  selector: 'app-campaign-form',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink],
  template: `
    <div class="form-wrapper card">
      <div class="form-banner">
        <div class="banner-overlay">
          <span class="banner-tag">💊 PharmaFlow</span>
          <h3>{{ isEditMode() ? 'Mettre à jour la campagne' : 'Lancer une nouvelle campagne' }}</h3>
          <p>Sensibilisez vos patients et pharmaciens avec des événements ciblés et mesurables.</p>
        </div>
      </div>

      <div class="form-container">
        <div class="form-header">
          <h2>{{ isEditMode() ? 'Modifier la campagne' : 'Nouvelle campagne' }}</h2>
          <a routerLink="/campaigns" class="btn btn-outline btn-sm">Retour</a>
        </div>

      @if (errorMessage()) {
        <div class="alert-error">{{ errorMessage() }}</div>
      }

      <form [formGroup]="form" (ngSubmit)="onSubmit()">
        <div class="form-group">
          <label for="title">Titre de la campagne *</label>
          <input id="title" type="text" class="form-control" formControlName="title" placeholder="Ex: Prévention grippe saisonnière">
          @if (form.get('title')?.touched && form.get('title')?.errors) {
            <span class="error-text">
              @if (form.get('title')?.errors?.['required']) { Le titre est obligatoire. }
              @else if (form.get('title')?.errors?.['minlength']) { Le titre doit contenir au moins 3 caractères. }
            </span>
          }
        </div>

        <div class="form-group">
          <label for="objective">Objectif *</label>
          <input id="objective" type="text" class="form-control" formControlName="objective" placeholder="Ex: Sensibiliser 500 patients">
          @if (form.get('objective')?.touched && form.get('objective')?.errors) {
            <span class="error-text">
              @if (form.get('objective')?.errors?.['required']) { L'objectif est obligatoire. }
              @else if (form.get('objective')?.errors?.['minlength']) { L'objectif doit contenir au moins 3 caractères. }
            </span>
          }
        </div>

        <div class="form-group">
          <label for="targetAudience">Public cible *</label>
          <input id="targetAudience" type="text" class="form-control" formControlName="targetAudience" placeholder="Ex: Pharmaciens et grand public">
          @if (form.get('targetAudience')?.touched && form.get('targetAudience')?.errors) {
            <span class="error-text">
              @if (form.get('targetAudience')?.errors?.['required']) { Le public cible est obligatoire. }
              @else if (form.get('targetAudience')?.errors?.['minlength']) { Le public cible doit contenir au moins 3 caractères. }
            </span>
          }
        </div>

        <div class="form-row">
          <div class="form-group">
            <label for="startDate">Date de début *</label>
            <input id="startDate" type="date" class="form-control" formControlName="startDate" [min]="today">
            @if (form.get('startDate')?.touched && form.get('startDate')?.errors?.['required']) {
              <span class="error-text">La date de début est obligatoire.</span>
            }
          </div>

          <div class="form-group">
            <label for="endDate">Date de fin *</label>
            <input id="endDate" type="date" class="form-control" formControlName="endDate" [min]="form.get('startDate')?.value || today">
            @if (form.get('endDate')?.touched && form.get('endDate')?.errors?.['required']) {
              <span class="error-text">La date de fin est obligatoire.</span>
            }
            @if (form.errors?.['dateRangeInvalid'] && form.get('endDate')?.touched) {
              <span class="error-text">La date de fin doit être postérieure ou égale à la date de début.</span>
            }
          </div>
        </div>

        <div class="form-group">
          <label for="description">Description *</label>
          <textarea id="description" rows="4" class="form-control" formControlName="description" placeholder="Détails de la campagne (min. 10 caractères)..."></textarea>
          @if (form.get('description')?.touched && form.get('description')?.errors) {
            <span class="error-text">
              @if (form.get('description')?.errors?.['required']) { La description est obligatoire. }
              @else if (form.get('description')?.errors?.['minlength']) { La description doit contenir au moins 10 caractères. }
            </span>
          }
        </div>

        <div class="form-actions">
          <a routerLink="/campaigns" class="btn btn-outline">Annuler</a>
          <button type="submit" class="btn btn-primary" [disabled]="form.invalid || submitting()">
            {{ submitting() ? 'Enregistrement...' : (isEditMode() ? 'Mettre à jour' : 'Créer la campagne') }}
          </button>
        </div>
      </form>
      </div>
    </div>
  `,
  styles: [`
    .form-wrapper {
      max-width: 920px;
      margin: 0 auto;
      padding: 0;
      overflow: hidden;
      display: grid;
      grid-template-columns: 300px 1fr;
    }

    .form-banner {
      background-image: url('/images/campaign-cover-1.jpg');
      background-size: cover;
      background-position: center;
      background-color: #1B6B93;
      position: relative;
      min-height: 100%;
    }

    .banner-overlay {
      position: absolute;
      inset: 0;
      background: linear-gradient(180deg, rgba(27, 107, 147, 0.78) 0%, rgba(26, 31, 46, 0.92) 100%);
      padding: 2rem 1.5rem;
      display: flex;
      flex-direction: column;
      justify-content: flex-end;
      color: #ffffff;
      gap: 0.6rem;
    }

    .banner-tag {
      background: rgba(255, 255, 255, 0.18);
      padding: 0.25rem 0.7rem;
      border-radius: 9999px;
      font-size: 0.78rem;
      font-weight: 600;
      width: fit-content;
    }

    .banner-overlay h3 {
      font-size: 1.25rem;
      font-weight: 700;
      line-height: 1.3;
    }

    .banner-overlay p {
      font-size: 0.85rem;
      color: #cbd5e1;
    }

    .form-container {
      padding: 2rem;
    }

    @media (max-width: 820px) {
      .form-wrapper {
        grid-template-columns: 1fr;
      }
      .form-banner {
        min-height: 160px;
      }
    }

    .form-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
      margin-bottom: 1.5rem;
      padding-bottom: 1rem;
      border-bottom: 1px solid #e2e8f0;
    }

    .form-header h2 {
      font-size: 1.25rem;
      font-weight: 700;
      color: #0f172a;
    }

    .form-row {
      display: grid;
      grid-template-columns: 1fr 1fr;
      gap: 1rem;
    }

    .form-actions {
      display: flex;
      justify-content: flex-end;
      gap: 0.75rem;
      margin-top: 1.5rem;
    }

    .alert-error {
      background-color: #fef2f2;
      border: 1px solid #fecaca;
      color: #991b1b;
      padding: 0.75rem 1rem;
      border-radius: 8px;
      margin-bottom: 1rem;
      font-size: 0.88rem;
    }

    @media (max-width: 600px) {
      .form-row {
        grid-template-columns: 1fr;
      }
    }
  `]
})
export class CampaignFormComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly campaignService = inject(CampaignService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);

  isEditMode = signal<boolean>(false);
  submitting = signal<boolean>(false);
  errorMessage = signal<string | null>(null);
  private campaignId: string | null = null;

  today = new Date().toISOString().split('T')[0];

  form = this.fb.nonNullable.group({
    title: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(100)]],
    objective: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(200)]],
    targetAudience: ['', [Validators.required, Validators.minLength(3)]],
    startDate: ['', Validators.required],
    endDate: ['', Validators.required],
    description: ['', [Validators.required, Validators.minLength(10), Validators.maxLength(1000)]]
  }, { validators: dateRangeValidator });

  ngOnInit(): void {
    this.campaignId = this.route.snapshot.paramMap.get('id');
    if (this.campaignId) {
      this.isEditMode.set(true);
      this.campaignService.getCampaignById(this.campaignId).subscribe({
        next: (c) => this.form.patchValue({
          title: c.title,
          objective: c.objective,
          targetAudience: c.targetAudience,
          startDate: c.startDate,
          endDate: c.endDate,
          description: c.description
        }),
        error: () => this.errorMessage.set('Impossible de charger la campagne.')
      });
    }
  }

  onSubmit(): void {
    if (this.form.invalid) return;
    this.submitting.set(true);
    this.errorMessage.set(null);

    const payload = this.form.getRawValue();
    const request$ = this.isEditMode() && this.campaignId
      ? this.campaignService.updateCampaign(this.campaignId, payload)
      : this.campaignService.createCampaign(payload);

    request$.subscribe({
      next: () => {
        this.submitting.set(false);
        this.router.navigate(['/campaigns']);
      },
      error: (err) => {
        this.submitting.set(false);
        this.errorMessage.set(err?.error?.message || 'Une erreur est survenue lors de l\'enregistrement.');
      }
    });
  }
}

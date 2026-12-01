import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { CampaignService } from '../../services/campaign.service';
import { Campaign, CampaignEvent, CampaignStats } from '../../models/campaign.model';

@Component({
  selector: 'app-campaign-detail',
  standalone: true,
  imports: [CommonModule, RouterLink],
  template: `
    <div class="detail-container">
      <div class="top-bar">
        <a routerLink="/campaigns" class="btn btn-outline btn-sm">← Retour aux campagnes</a>
        @if (campaign()) {
          <div class="status-actions">
            @if (campaign()!.status === 'DRAFT') {
              <button class="btn btn-success btn-sm" (click)="activate()">Activer</button>
            }
            @if (campaign()!.status === 'ACTIVE') {
              <button class="btn btn-primary btn-sm" (click)="complete()">Terminer</button>
            }
            @if (campaign()!.status !== 'COMPLETED' && campaign()!.status !== 'CANCELLED') {
              <button class="btn btn-danger btn-sm" (click)="cancel()">Annuler</button>
            }
          </div>
        }
      </div>

      @if (campaign()) {
        <div class="card hero-card">
          <div class="hero-banner">
            <img src="/images/campaign-cover-2.jpg" alt="Campagne" class="hero-img">
          </div>
          <div class="hero-content">
          <div class="hero-header">
            <div>
              <span class="badge" [ngClass]="'badge-' + (campaign()!.status || 'draft').toLowerCase()">
                {{ campaign()!.status }}
              </span>
              <h2>{{ campaign()!.title }}</h2>
            </div>
            <a [routerLink]="['/campaigns', campaign()!.id, 'edit']" class="btn btn-outline btn-sm">Modifier</a>
          </div>
          <p class="hero-desc">{{ campaign()!.description }}</p>
          <div class="hero-meta">
            <span><strong>Objectif :</strong> {{ campaign()!.objective }}</span>
            <span><strong>Public cible :</strong> {{ campaign()!.targetAudience }}</span>
            <span><strong>Période :</strong> {{ campaign()!.startDate }} → {{ campaign()!.endDate }}</span>
          </div>
          </div>
        </div>

        @if (stats()) {
          <div class="stats-grid">
            <div class="stat-card card">
              <span class="stat-label">Événements</span>
              <span class="stat-value">{{ stats()!.totalEvents }}</span>
            </div>
            <div class="stat-card card">
              <span class="stat-label">Inscriptions</span>
              <span class="stat-value">{{ stats()!.totalRegistrations }}</span>
            </div>
            <div class="stat-card card">
              <span class="stat-label">Note moyenne</span>
              <span class="stat-value">{{ stats()!.averageRating }} / 5</span>
            </div>
            <div class="stat-card card">
              <span class="stat-label">Taux de complétion</span>
              <span class="stat-value">{{ stats()!.completionRate }}%</span>
            </div>
          </div>
        }

        <div class="events-section">
          <div class="section-header">
            <h3>Événements de la campagne</h3>
            <a [routerLink]="['/campaigns', campaign()!.id, 'events', 'new']" class="btn btn-secondary btn-sm">
              + Ajouter un événement
            </a>
          </div>

          @if (events().length === 0) {
            <div class="card empty-events">
              <p>Aucun événement planifié pour cette campagne.</p>
            </div>
          } @else {
            <div class="events-list">
              @for (event of events(); track event.id) {
                <div class="card event-card">
                  <div class="event-info">
                    <div class="event-top">
                      <span class="badge" [ngClass]="'badge-' + (event.status || 'scheduled').toLowerCase()">
                        {{ event.status }}
                      </span>
                      <span class="event-date">📅 {{ event.eventDate }} ({{ event.startTime }} - {{ event.endTime }})</span>
                    </div>
                    <h4>{{ event.title }}</h4>
                    <p class="event-loc">📍 {{ event.location }} · 👥 {{ event.currentParticipants || 0 }} / {{ event.maxParticipants }} inscrits</p>
                  </div>
                  <div class="event-actions">
                    <a [routerLink]="['/campaigns/events', event.id]" class="btn btn-primary btn-sm">Gérer</a>
                    <button class="btn btn-danger btn-sm" (click)="deleteEvent(event.id!)">Supprimer</button>
                  </div>
                </div>
              }
            </div>
          }
        </div>
      }
    </div>
  `,
  styles: [`
    .detail-container {
      display: flex;
      flex-direction: column;
      gap: 1.5rem;
    }

    .top-bar {
      display: flex;
      justify-content: space-between;
      align-items: center;
      flex-wrap: wrap;
      gap: 0.75rem;
    }

    .status-actions {
      display: flex;
      gap: 0.5rem;
    }

    .hero-card {
      padding: 0;
      overflow: hidden;
    }

    .hero-banner {
      height: 200px;
      width: 100%;
      overflow: hidden;
    }

    .hero-img {
      width: 100%;
      height: 100%;
      object-fit: cover;
    }

    .hero-content {
      padding: 1.5rem;
    }

    .hero-header {
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
      margin-bottom: 0.75rem;
    }

    .hero-header h2 {
      font-size: 1.5rem;
      font-weight: 700;
      margin-top: 0.5rem;
      color: #0f172a;
    }

    .hero-desc {
      color: #475569;
      margin-bottom: 1rem;
    }

    .hero-meta {
      display: flex;
      flex-wrap: wrap;
      gap: 1.5rem;
      font-size: 0.88rem;
      color: #334155;
      padding-top: 1rem;
      border-top: 1px solid #f1f5f9;
    }

    .stats-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
      gap: 1rem;
    }

    .stat-card {
      display: flex;
      flex-direction: column;
      gap: 0.25rem;
      padding: 1.15rem;
    }

    .stat-label {
      font-size: 0.8rem;
      color: #64748b;
      font-weight: 500;
    }

    .stat-value {
      font-size: 1.5rem;
      font-weight: 700;
      color: #1B6B93;
    }

    .section-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
      margin-bottom: 1rem;
    }

    .events-list {
      display: flex;
      flex-direction: column;
      gap: 0.85rem;
    }

    .event-card {
      display: flex;
      justify-content: space-between;
      align-items: center;
      gap: 1rem;
      flex-wrap: wrap;
    }

    .event-top {
      display: flex;
      align-items: center;
      gap: 0.75rem;
      margin-bottom: 0.4rem;
    }

    .event-date {
      font-size: 0.82rem;
      color: #64748b;
    }

    .event-card h4 {
      font-size: 1.05rem;
      font-weight: 600;
      color: #0f172a;
      margin-bottom: 0.25rem;
    }

    .event-loc {
      font-size: 0.85rem;
      color: #475569;
    }

    .event-actions {
      display: flex;
      gap: 0.5rem;
    }

    .empty-events {
      text-align: center;
      color: #64748b;
      padding: 2rem;
    }
  `]
})
export class CampaignDetailComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly campaignService = inject(CampaignService);

  campaign = signal<Campaign | null>(null);
  events = signal<CampaignEvent[]>([]);
  stats = signal<CampaignStats | null>(null);
  private campaignId = '';

  ngOnInit(): void {
    this.campaignId = this.route.snapshot.paramMap.get('id') || '';
    if (this.campaignId) {
      this.loadAll();
    }
  }

  loadAll(): void {
    this.campaignService.getCampaignById(this.campaignId).subscribe(c => this.campaign.set(c));
    this.campaignService.getEventsByCampaign(this.campaignId).subscribe(e => this.events.set(e));
    this.campaignService.getCampaignStats(this.campaignId).subscribe(s => this.stats.set(s));
  }

  activate(): void {
    this.campaignService.activateCampaign(this.campaignId).subscribe(() => this.loadAll());
  }

  complete(): void {
    this.campaignService.completeCampaign(this.campaignId).subscribe(() => this.loadAll());
  }

  cancel(): void {
    this.campaignService.cancelCampaign(this.campaignId).subscribe(() => this.loadAll());
  }

  deleteEvent(eventId: string): void {
    if (confirm('Supprimer cet événement ?')) {
      this.campaignService.deleteEvent(eventId).subscribe(() => this.loadAll());
    }
  }
}

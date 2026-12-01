import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { CampaignService } from '../../services/campaign.service';
import { Campaign, CampaignStatus } from '../../models/campaign.model';

@Component({
  selector: 'app-campaign-list',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  template: `
    <div class="page-container">
      @if (toastMessage()) {
        <div class="toast-banner" [class.toast-error]="toastType() === 'error'">
          <span>{{ toastMessage() }}</span>
        </div>
      }

      <div class="page-header">
        <div>
          <h2>Campagnes de sensibilisation</h2>
          <p class="subtitle">Planifiez, activez et suivez vos campagnes pharmaceutiques</p>
        </div>
        <div class="header-actions">
          <div class="view-toggle" role="group" aria-label="Mode d'affichage">
            <button
              class="toggle-btn"
              [class.active]="viewMode() === 'grid'"
              (click)="viewMode.set('grid')"
              title="Vue Cartes"
            >
              ▦ Cartes
            </button>
            <button
              class="toggle-btn"
              [class.active]="viewMode() === 'table'"
              (click)="viewMode.set('table')"
              title="Vue Tableau"
            >
              ☰ Tableau
            </button>
          </div>
          <a routerLink="/campaigns/new" class="btn btn-primary">+ Nouvelle campagne</a>
        </div>
      </div>

      <!-- KPI Stats -->
      <div class="kpi-grid">
        <div class="kpi-card kpi-total">
          <div class="kpi-icon">📢</div>
          <div class="kpi-info">
            <span class="kpi-label">Total campagnes</span>
            <span class="kpi-value">{{ campaigns().length }}</span>
          </div>
        </div>
        <div class="kpi-card kpi-active">
          <div class="kpi-icon">🟢</div>
          <div class="kpi-info">
            <span class="kpi-label">Actives</span>
            <span class="kpi-value">{{ countByStatus('ACTIVE') }}</span>
          </div>
        </div>
        <div class="kpi-card kpi-completed">
          <div class="kpi-icon">✅</div>
          <div class="kpi-info">
            <span class="kpi-label">Terminées</span>
            <span class="kpi-value">{{ countByStatus('COMPLETED') }}</span>
          </div>
        </div>
        <div class="kpi-card kpi-cancelled">
          <div class="kpi-icon">⛔</div>
          <div class="kpi-info">
            <span class="kpi-label">Annulées</span>
            <span class="kpi-value">{{ countByStatus('CANCELLED') }}</span>
          </div>
        </div>
      </div>

      <!-- Filters + Search -->
      <div class="toolbar">
        <div class="filters-bar">
          <button
            class="filter-chip"
            [class.active]="selectedStatus() === 'ALL'"
            (click)="filterByStatus('ALL')"
          >
            Toutes ({{ campaigns().length }})
          </button>
          @for (status of statuses; track status) {
            <button
              class="filter-chip"
              [class.active]="selectedStatus() === status"
              (click)="filterByStatus(status)"
            >
              {{ status }} ({{ countByStatus(status) }})
            </button>
          }
        </div>

        <div class="search-box">
          <span class="search-icon">🔍</span>
          <input
            type="text"
            class="search-input"
            placeholder="Rechercher par titre ou public..."
            [ngModel]="searchQuery()"
            (ngModelChange)="onSearch($event)"
          />
        </div>
      </div>

      @if (loading()) {
        <div class="empty-state card">
          <p>Chargement des campagnes...</p>
        </div>
      } @else if (error()) {
        <div class="error-banner card">
          <p>{{ error() }}</p>
          <button class="btn btn-outline btn-sm" (click)="loadCampaigns()">Réessayer</button>
        </div>
      } @else if (filteredCampaigns().length === 0) {
        <div class="empty-state card">
          <span class="empty-icon">📢</span>
          <h3>Aucune campagne trouvée</h3>
          <p>Créez votre première campagne de sensibilisation ou modifiez vos filtres.</p>
          <a routerLink="/campaigns/new" class="btn btn-primary">Créer une campagne</a>
        </div>
      } @else if (viewMode() === 'grid') {
        <div class="campaigns-grid">
          @for (campaign of filteredCampaigns(); track campaign.id; let i = $index) {
            <div class="campaign-card card">
              <div class="card-cover" [style.background-image]="'url(' + getCoverImage(i) + ')'">
                <div class="cover-overlay">
                  <span class="badge" [ngClass]="'badge-' + (campaign.status || 'draft').toLowerCase()">
                    {{ campaign.status || 'DRAFT' }}
                  </span>
                  <span class="audience-pill">🎯 {{ campaign.targetAudience }}</span>
                </div>
              </div>

              <div class="card-body">
                <h3 class="card-title">{{ campaign.title }}</h3>
                <p class="card-desc">{{ campaign.description }}</p>

                <div class="card-meta">
                  <span>📅 {{ campaign.startDate }} → {{ campaign.endDate }}</span>
                </div>

                <div class="card-actions">
                  <a [routerLink]="['/campaigns', campaign.id]" class="btn btn-primary btn-sm">Détails</a>
                  <a [routerLink]="['/campaigns', campaign.id, 'edit']" class="btn btn-outline btn-sm">Modifier</a>
                  @if (campaign.status === 'DRAFT') {
                    <button class="btn btn-success btn-sm" (click)="activate(campaign.id!)">Activer</button>
                  }
                  <button class="btn btn-danger btn-sm" (click)="deleteCampaign(campaign.id!)">Supprimer</button>
                </div>
              </div>
            </div>
          }
        </div>
      } @else {
        <div class="table-card card">
          <div class="table-responsive">
            <table class="campaigns-table">
              <thead>
                <tr>
                  <th>Campagne</th>
                  <th>Public cible</th>
                  <th>Période</th>
                  <th>Statut</th>
                  <th class="text-right">Actions</th>
                </tr>
              </thead>
              <tbody>
                @for (campaign of filteredCampaigns(); track campaign.id) {
                  <tr>
                    <td>
                      <div class="table-title">{{ campaign.title }}</div>
                      <div class="table-desc">{{ campaign.description }}</div>
                    </td>
                    <td>
                      <span class="audience-tag">🎯 {{ campaign.targetAudience }}</span>
                    </td>
                    <td class="table-dates">
                      {{ campaign.startDate }} → {{ campaign.endDate }}
                    </td>
                    <td>
                      <span class="badge" [ngClass]="'badge-' + (campaign.status || 'draft').toLowerCase()">
                        {{ campaign.status || 'DRAFT' }}
                      </span>
                    </td>
                    <td class="text-right">
                      <div class="table-actions">
                        <a [routerLink]="['/campaigns', campaign.id]" class="btn btn-primary btn-sm">Détails</a>
                        <a [routerLink]="['/campaigns', campaign.id, 'edit']" class="btn btn-outline btn-sm">Modifier</a>
                        @if (campaign.status === 'DRAFT') {
                          <button class="btn btn-success btn-sm" (click)="activate(campaign.id!)">Activer</button>
                        }
                        <button class="btn btn-danger btn-sm" (click)="deleteCampaign(campaign.id!)">Supprimer</button>
                      </div>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        </div>
      }
    </div>
  `,
  styles: [`
    .page-container {
      position: relative;
    }

    .toast-banner {
      position: fixed;
      bottom: 1.5rem;
      right: 1.5rem;
      background: #0f172a;
      color: #ffffff;
      padding: 0.75rem 1.25rem;
      border-radius: 10px;
      font-size: 0.88rem;
      font-weight: 500;
      box-shadow: 0 10px 25px rgba(15, 23, 42, 0.25);
      z-index: 1000;
      border-left: 4px solid #10b981;
      animation: slideIn 0.2s ease-out;
    }

    .toast-banner.toast-error {
      border-left-color: #ef4444;
    }

    @keyframes slideIn {
      from { transform: translateY(12px); opacity: 0; }
      to { transform: translateY(0); opacity: 1; }
    }

    .page-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
      margin-bottom: 1.5rem;
      flex-wrap: wrap;
      gap: 1rem;
    }

    .page-header h2 {
      font-size: 1.5rem;
      font-weight: 800;
      color: #0f172a;
      letter-spacing: -0.02em;
    }

    .subtitle {
      color: #64748b;
      font-size: 0.9rem;
      margin-top: 0.15rem;
    }

    .header-actions {
      display: flex;
      align-items: center;
      gap: 0.75rem;
      flex-wrap: wrap;
    }

    .view-toggle {
      display: inline-flex;
      background: #f1f5f9;
      padding: 0.25rem;
      border-radius: 10px;
      border: 1px solid #e2e8f0;
    }

    .toggle-btn {
      border: none;
      background: transparent;
      padding: 0.4rem 0.85rem;
      border-radius: 7px;
      font-size: 0.82rem;
      font-weight: 600;
      color: #64748b;
      cursor: pointer;
      transition: all 0.15s ease;
    }

    .toggle-btn.active {
      background: #ffffff;
      color: #0f172a;
      box-shadow: 0 1px 3px rgba(15, 23, 42, 0.1);
    }

    .kpi-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(190px, 1fr));
      gap: 1rem;
      margin-bottom: 1.5rem;
    }

    .kpi-card {
      background: #ffffff;
      border: 1px solid #e2e8f0;
      border-radius: 14px;
      padding: 1rem 1.25rem;
      display: flex;
      align-items: center;
      gap: 1rem;
      box-shadow: 0 1px 3px rgba(15, 23, 42, 0.04);
      transition: transform 0.15s ease, box-shadow 0.15s ease;
    }

    .kpi-card:hover {
      transform: translateY(-2px);
      box-shadow: 0 8px 20px rgba(15, 23, 42, 0.06);
    }

    .kpi-icon {
      width: 44px;
      height: 44px;
      border-radius: 12px;
      display: flex;
      align-items: center;
      justify-content: center;
      font-size: 1.25rem;
      background: #f8fafc;
    }

    .kpi-total .kpi-icon { background: #eff6ff; }
    .kpi-active .kpi-icon { background: #ecfdf5; }
    .kpi-completed .kpi-icon { background: #f0f9ff; }
    .kpi-cancelled .kpi-icon { background: #fef2f2; }

    .kpi-info {
      display: flex;
      flex-direction: column;
    }

    .kpi-label {
      font-size: 0.78rem;
      font-weight: 600;
      color: #64748b;
      text-transform: uppercase;
      letter-spacing: 0.03em;
    }

    .kpi-value {
      font-size: 1.5rem;
      font-weight: 800;
      color: #0f172a;
      line-height: 1.2;
    }

    .toolbar {
      display: flex;
      justify-content: space-between;
      align-items: center;
      gap: 1rem;
      margin-bottom: 1.5rem;
      flex-wrap: wrap;
    }

    .filters-bar {
      display: flex;
      gap: 0.5rem;
      flex-wrap: wrap;
    }

    .filter-chip {
      padding: 0.42rem 0.9rem;
      border-radius: 9999px;
      border: 1px solid #e2e8f0;
      background: #fff;
      font-size: 0.82rem;
      font-weight: 600;
      color: #475569;
      cursor: pointer;
      transition: all 0.15s ease;
    }

    .filter-chip:hover {
      border-color: #cbd5e1;
      background: #f8fafc;
    }

    .filter-chip.active {
      background: #0284c7;
      color: #fff;
      border-color: #0284c7;
      box-shadow: 0 2px 6px rgba(2, 132, 199, 0.25);
    }

    .search-box {
      position: relative;
      min-width: 240px;
      flex: 1;
      max-width: 320px;
    }

    .search-icon {
      position: absolute;
      left: 0.85rem;
      top: 50%;
      transform: translateY(-50%);
      font-size: 0.85rem;
      opacity: 0.6;
      pointer-events: none;
    }

    .search-input {
      width: 100%;
      padding: 0.5rem 0.9rem 0.5rem 2.3rem;
      border: 1px solid #e2e8f0;
      border-radius: 9999px;
      font-size: 0.85rem;
      background: #ffffff;
      color: #0f172a;
      outline: none;
      transition: border-color 0.15s ease, box-shadow 0.15s ease;
    }

    .search-input:focus {
      border-color: #0284c7;
      box-shadow: 0 0 0 3px rgba(2, 132, 199, 0.12);
    }

    .campaigns-grid {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(330px, 1fr));
      gap: 1.25rem;
    }

    .campaign-card {
      padding: 0;
      overflow: hidden;
      display: flex;
      flex-direction: column;
      border-radius: 14px;
      border: 1px solid #e2e8f0;
      transition: transform 0.2s ease, box-shadow 0.2s ease;
    }

    .campaign-card:hover {
      transform: translateY(-3px);
      box-shadow: 0 12px 24px rgba(15, 23, 42, 0.08);
    }

    .card-cover {
      height: 145px;
      background-size: cover;
      background-position: center;
      position: relative;
    }

    .cover-overlay {
      position: absolute;
      inset: 0;
      background: linear-gradient(180deg, rgba(15, 23, 42, 0.5) 0%, rgba(15, 23, 42, 0.1) 100%);
      padding: 0.85rem 1rem;
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
    }

    .audience-pill {
      background: rgba(255, 255, 255, 0.94);
      color: #0f172a;
      font-size: 0.75rem;
      font-weight: 600;
      padding: 0.25rem 0.65rem;
      border-radius: 9999px;
      box-shadow: 0 2px 6px rgba(0, 0, 0, 0.1);
    }

    .card-body {
      padding: 1.25rem;
      display: flex;
      flex-direction: column;
      flex: 1;
    }

    .card-title {
      font-size: 1.1rem;
      font-weight: 700;
      color: #0f172a;
      margin-bottom: 0.4rem;
    }

    .card-desc {
      font-size: 0.88rem;
      color: #475569;
      line-height: 1.5;
      margin-bottom: 1rem;
      display: -webkit-box;
      -webkit-line-clamp: 2;
      -webkit-box-orient: vertical;
      overflow: hidden;
    }

    .card-meta {
      font-size: 0.8rem;
      color: #64748b;
      margin-bottom: 1rem;
      padding-top: 0.75rem;
      border-top: 1px solid #f1f5f9;
    }

    .card-actions {
      display: flex;
      gap: 0.5rem;
      flex-wrap: wrap;
      margin-top: auto;
    }

    .table-card {
      padding: 0;
      overflow: hidden;
      border-radius: 14px;
      border: 1px solid #e2e8f0;
    }

    .table-responsive {
      overflow-x: auto;
    }

    .campaigns-table {
      width: 100%;
      border-collapse: collapse;
      font-size: 0.88rem;
    }

    .campaigns-table th {
      background: #f8fafc;
      color: #475569;
      font-weight: 700;
      text-transform: uppercase;
      font-size: 0.75rem;
      letter-spacing: 0.04em;
      padding: 0.9rem 1.25rem;
      text-align: left;
      border-bottom: 1px solid #e2e8f0;
    }

    .campaigns-table td {
      padding: 1rem 1.25rem;
      border-bottom: 1px solid #f1f5f9;
      vertical-align: middle;
    }

    .campaigns-table tbody tr:hover {
      background: #f8fafc;
    }

    .table-title {
      font-weight: 700;
      color: #0f172a;
    }

    .table-desc {
      font-size: 0.8rem;
      color: #64748b;
      max-width: 280px;
      white-space: nowrap;
      overflow: hidden;
      text-overflow: ellipsis;
    }

    .audience-tag {
      background: #f1f5f9;
      color: #334155;
      padding: 0.25rem 0.65rem;
      border-radius: 9999px;
      font-size: 0.78rem;
      font-weight: 600;
      white-space: nowrap;
    }

    .table-dates {
      color: #475569;
      white-space: nowrap;
      font-size: 0.83rem;
    }

    .text-right {
      text-align: right !important;
    }

    .table-actions {
      display: inline-flex;
      gap: 0.4rem;
      justify-content: flex-end;
      flex-wrap: wrap;
    }

    .empty-state {
      text-align: center;
      padding: 3rem 1.5rem;
    }

    .empty-icon {
      font-size: 2.5rem;
      display: block;
      margin-bottom: 0.75rem;
    }

    .empty-state h3 {
      margin-bottom: 0.4rem;
      color: #0f172a;
    }

    .empty-state p {
      color: #64748b;
      margin-bottom: 1.25rem;
    }

    .error-banner {
      background: #fef2f2;
      border: 1px solid #fecaca;
      color: #991b1b;
      display: flex;
      justify-content: space-between;
      align-items: center;
    }
  `]
})
export class CampaignListComponent implements OnInit {
  private readonly campaignService = inject(CampaignService);

  campaigns = signal<Campaign[]>([]);
  filteredCampaigns = signal<Campaign[]>([]);
  selectedStatus = signal<string>('ALL');
  searchQuery = signal<string>('');
  viewMode = signal<'grid' | 'table'>('grid');
  loading = signal<boolean>(true);
  error = signal<string | null>(null);
  toastMessage = signal<string | null>(null);
  toastType = signal<'success' | 'error'>('success');

  statuses = Object.values(CampaignStatus);

  private readonly coverImages = [
    '/images/campaign-cover-1.jpg',
    '/images/campaign-cover-2.jpg',
    '/images/event-cover.jpg'
  ];

  getCoverImage(index: number): string {
    return this.coverImages[index % this.coverImages.length];
  }

  countByStatus(status: string): number {
    return this.campaigns().filter(c => c.status === status).length;
  }

  ngOnInit(): void {
    this.loadCampaigns();
  }

  loadCampaigns(): void {
    this.loading.set(true);
    this.error.set(null);
    this.campaignService.getAllCampaigns().subscribe({
      next: (data) => {
        this.campaigns.set(data);
        this.applyFilter();
        this.loading.set(false);
      },
      error: () => {
        this.error.set('Impossible de charger les campagnes. Vérifiez que le backend est démarré.');
        this.loading.set(false);
      }
    });
  }

  filterByStatus(status: string): void {
    this.selectedStatus.set(status);
    this.applyFilter();
  }

  onSearch(query: string): void {
    this.searchQuery.set(query);
    this.applyFilter();
  }

  private applyFilter(): void {
    const status = this.selectedStatus();
    const q = this.searchQuery().trim().toLowerCase();

    let result = this.campaigns();
    if (status !== 'ALL') {
      result = result.filter(c => c.status === status);
    }
    if (q) {
      result = result.filter(c =>
        (c.title || '').toLowerCase().includes(q) ||
        (c.targetAudience || '').toLowerCase().includes(q) ||
        (c.description || '').toLowerCase().includes(q)
      );
    }
    this.filteredCampaigns.set(result);
  }

  activate(id: string): void {
    this.campaignService.activateCampaign(id).subscribe({
      next: () => {
        this.showToast('Campagne activée avec succès.');
        this.loadCampaigns();
      },
      error: () => this.showToast('Erreur lors de l’activation.', 'error')
    });
  }

  deleteCampaign(id: string): void {
    if (confirm('Voulez-vous vraiment supprimer cette campagne ?')) {
      this.campaignService.deleteCampaign(id).subscribe({
        next: () => {
          this.showToast('Campagne supprimée.');
          this.loadCampaigns();
        },
        error: () => this.showToast('Erreur lors de la suppression.', 'error')
      });
    }
  }

  private showToast(message: string, type: 'success' | 'error' = 'success'): void {
    this.toastMessage.set(message);
    this.toastType.set(type);
    setTimeout(() => this.toastMessage.set(null), 3000);
  }
}

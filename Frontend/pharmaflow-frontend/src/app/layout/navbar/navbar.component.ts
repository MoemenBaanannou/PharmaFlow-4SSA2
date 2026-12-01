import { Component, Input } from '@angular/core';

@Component({
  selector: 'app-navbar',
  standalone: true,
  template: `
    <header class="navbar">
      <div class="navbar-left">
        <h1 class="page-title">{{ title }}</h1>
      </div>
      <div class="navbar-right">
        <span class="status-dot"></span>
        <span class="status-text">Campaign Service</span>
      </div>
    </header>
  `,
  styles: [`
    .navbar {
      height: 64px;
      background-color: #ffffff;
      border-bottom: 1px solid #e2e8f0;
      padding: 0 2rem;
      display: flex;
      align-items: center;
      justify-content: space-between;
      position: sticky;
      top: 0;
      z-index: 50;
    }

    .page-title {
      font-size: 1.15rem;
      font-weight: 600;
      color: #0f172a;
    }

    .navbar-right {
      display: flex;
      align-items: center;
      gap: 0.5rem;
      font-size: 0.82rem;
      color: #64748b;
      background: #f1f5f9;
      padding: 0.35rem 0.85rem;
      border-radius: 9999px;
    }

    .status-dot {
      width: 8px;
      height: 8px;
      border-radius: 50%;
      background-color: #10b981;
    }
  `]
})
export class NavbarComponent {
  @Input() title = 'Gestion des Campagnes';
}

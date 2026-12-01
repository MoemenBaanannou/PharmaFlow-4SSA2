import { Component } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';

@Component({
  selector: 'app-sidebar',
  standalone: true,
  imports: [RouterLink, RouterLinkActive],
  template: `
    <aside class="sidebar">
      <div class="brand">
        <span class="brand-icon">💊</span>
        <div class="brand-text">
          <span class="brand-name">PharmaFlow</span>
          <span class="brand-sub">Supply Chain</span>
        </div>
      </div>

      <nav class="nav-menu">
        <span class="nav-section">Modules</span>
        <a routerLink="/campaigns" routerLinkActive="active" class="nav-item">
          <span class="nav-icon">📢</span>
          <span>Campagnes</span>
        </a>
        <a routerLink="/campaigns/new" routerLinkActive="active" class="nav-item">
          <span class="nav-icon">➕</span>
          <span>Nouvelle campagne</span>
        </a>
      </nav>

      <div class="sidebar-footer">
        <div class="user-badge">
          <div class="avatar">O</div>
          <div class="user-info">
            <span class="user-name">Organisateur</span>
            <span class="user-role">Campagnes & Événements</span>
          </div>
        </div>
      </div>
    </aside>
  `,
  styles: [`
    .sidebar {
      width: 250px;
      min-height: 100vh;
      background-color: #1a1f2e;
      color: #e2e8f0;
      display: flex;
      flex-direction: column;
      padding: 1.5rem 1rem;
      position: fixed;
      top: 0;
      left: 0;
      bottom: 0;
      z-index: 100;
    }

    .brand {
      display: flex;
      align-items: center;
      gap: 0.75rem;
      padding: 0 0.5rem 1.5rem;
      border-bottom: 1px solid rgba(255, 255, 255, 0.08);
      margin-bottom: 1.5rem;
    }

    .brand-icon {
      font-size: 1.75rem;
      background: linear-gradient(135deg, #1B6B93, #4FC0D0);
      width: 42px;
      height: 42px;
      border-radius: 10px;
      display: flex;
      align-items: center;
      justify-content: center;
    }

    .brand-text {
      display: flex;
      flex-direction: column;
    }

    .brand-name {
      font-weight: 700;
      font-size: 1.1rem;
      color: #ffffff;
    }

    .brand-sub {
      font-size: 0.72rem;
      color: #4FC0D0;
      text-transform: uppercase;
      letter-spacing: 0.05em;
    }

    .nav-menu {
      display: flex;
      flex-direction: column;
      gap: 0.35rem;
      flex: 1;
    }

    .nav-section {
      font-size: 0.7rem;
      text-transform: uppercase;
      letter-spacing: 0.08em;
      color: #64748b;
      padding: 0 0.75rem;
      margin-bottom: 0.4rem;
    }

    .nav-item {
      display: flex;
      align-items: center;
      gap: 0.75rem;
      padding: 0.7rem 0.85rem;
      border-radius: 8px;
      color: #cbd5e1;
      text-decoration: none;
      font-size: 0.9rem;
      font-weight: 500;
      transition: all 0.2s ease;
    }

    .nav-item:hover {
      background-color: rgba(255, 255, 255, 0.07);
      color: #ffffff;
    }

    .nav-item.active {
      background-color: #1B6B93;
      color: #ffffff;
    }

    .sidebar-footer {
      border-top: 1px solid rgba(255, 255, 255, 0.08);
      padding-top: 1rem;
    }

    .user-badge {
      display: flex;
      align-items: center;
      gap: 0.75rem;
      padding: 0.4rem;
    }

    .avatar {
      width: 36px;
      height: 36px;
      border-radius: 50%;
      background-color: #4FC0D0;
      color: #1a1f2e;
      font-weight: 700;
      display: flex;
      align-items: center;
      justify-content: center;
    }

    .user-info {
      display: flex;
      flex-direction: column;
    }

    .user-name {
      font-size: 0.85rem;
      font-weight: 600;
      color: #ffffff;
    }

    .user-role {
      font-size: 0.72rem;
      color: #94a3b8;
    }

    @media (max-width: 768px) {
      .sidebar {
        width: 100%;
        min-height: auto;
        position: relative;
        flex-direction: row;
        justify-content: space-between;
        align-items: center;
        padding: 0.75rem 1rem;
      }
      .brand { border-bottom: none; margin-bottom: 0; padding: 0; }
      .nav-menu { flex-direction: row; flex: 0; }
      .nav-section, .sidebar-footer { display: none; }
    }
  `]
})
export class SidebarComponent {}

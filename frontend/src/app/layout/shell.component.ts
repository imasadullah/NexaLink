import { Component, inject, signal } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../core/auth.service';
import { PermissionDirective } from '../shared/permission.directive';

@Component({
  standalone: true,
  selector: 'app-shell',
  imports: [RouterLink, RouterLinkActive, RouterOutlet, PermissionDirective],
  template: `
    <div class="app-shell">
      <aside class="app-sidebar" [class.app-sidebar-collapsed]="collapsed()" aria-label="Main navigation">
        <a class="app-brand" routerLink="/" aria-label="NexaLink dashboard"><span class="app-brand-mark">N</span>@if (!collapsed()) { <span>NexaLink</span> }</a>
        <nav class="nav flex-column app-nav">
          <a class="nav-link" routerLink="/" routerLinkActive="active" [routerLinkActiveOptions]="{ exact: true }" *appHasPermission="'dashboard.view'">
            <span class="app-nav-icon" aria-hidden="true">⌂</span>@if (!collapsed()) { <span>Dashboard</span> }
          </a>
        </nav>
        <button class="btn btn-sm btn-outline-secondary app-collapse" type="button" (click)="collapsed.update(value => !value)" [attr.aria-expanded]="!collapsed()" aria-label="Toggle sidebar">
          <span aria-hidden="true">{{ collapsed() ? '›' : '‹' }}</span>@if (!collapsed()) { <span>Collapse</span> }
        </button>
      </aside>
      <section class="app-main">
        <header class="app-topbar">
          <button class="btn btn-sm btn-outline-secondary d-lg-none" type="button" (click)="collapsed.update(value => !value)" aria-label="Toggle navigation">☰</button>
          <span class="app-business-name">ISP Operations &amp; Management</span>
          <div class="dropdown">
            <button class="btn btn-light dropdown-toggle" type="button" (click)="userMenuOpen.update(value => !value)" [attr.aria-expanded]="userMenuOpen()">
              {{ auth.profile()?.fullName }}
            </button>
            @if (userMenuOpen()) {
              <div class="dropdown-menu dropdown-menu-end show app-user-menu">
                <div class="dropdown-item-text"><strong>{{ auth.profile()?.username }}</strong></div>
                <a class="dropdown-item" routerLink="/change-password">Change password</a>
                <a class="dropdown-item" routerLink="/logout">Switch user / Sign out</a>
              </div>
            }
          </div>
        </header>
        <main class="app-content"><router-outlet /></main>
      </section>
    </div>`
})
export class ShellComponent {
  readonly auth = inject(AuthService);
  readonly collapsed = signal(false);
  readonly userMenuOpen = signal(false);
}

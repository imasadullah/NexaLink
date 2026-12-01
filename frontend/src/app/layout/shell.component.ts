import { Component, inject, signal } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../core/auth.service';
import { PermissionDirective } from '../shared/permission.directive';

@Component({
  standalone: true,
  selector: 'app-shell',
  imports: [RouterLink, RouterLinkActive, RouterOutlet, PermissionDirective],
  template: `
    <div class="d-flex min-vh-100 bg-body-tertiary">
      <aside class="d-flex flex-column flex-shrink-0 p-3 bg-white border-end" [class.d-none]="collapsed()" aria-label="Main navigation">
        <a class="d-flex align-items-center gap-2 mb-4 text-decoration-none fw-bold text-body" routerLink="/" aria-label="NexaLink dashboard"><span class="badge text-bg-primary rounded-2 fs-5">N</span><span>exaLink</span></a>
        <nav class="nav nav-pills flex-column gap-1">
          <a class="nav-link d-flex align-items-center gap-2" routerLink="/" routerLinkActive="active" [routerLinkActiveOptions]="{ exact: true }" *appHasPermission="'dashboard.view'">
            <span aria-hidden="true">⌂</span>@if (!collapsed()) { <span>Dashboard</span> }
          </a>
        </nav>
      </aside>
      <section class="flex-grow-1 min-w-0">
        <header class="d-flex align-items-center justify-content-between gap-3 p-3 bg-white border-bottom">
          <button class="btn btn-sm btn-outline-secondary" type="button" (click)="collapsed.update(value => !value)" [attr.aria-expanded]="!collapsed()" aria-label="Toggle sidebar">☰</button>
          <span class="fw-semibold small">ISP Operations &amp; Management</span>
          <div class="dropdown position-relative">
            <button class="btn btn-light dropdown-toggle" type="button" (click)="userMenuOpen.update(value => !value)" [attr.aria-expanded]="userMenuOpen()">
              {{ auth.profile()?.fullName }}
            </button>
            @if (userMenuOpen()) {
              <div class="dropdown-menu dropdown-menu-end show position-absolute end-0">
                <div class="dropdown-item-text"><strong>{{ auth.profile()?.username }}</strong></div>
                <a class="dropdown-item" routerLink="/change-password">Change password</a>
                <a class="dropdown-item" routerLink="/logout">Switch user / Sign out</a>
              </div>
            }
          </div>
        </header>
        <main class="p-3"><router-outlet /></main>
      </section>
    </div>`
})
export class ShellComponent {
  readonly auth = inject(AuthService);
  readonly collapsed = signal(false);
  readonly userMenuOpen = signal(false);
}

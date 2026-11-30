import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { AuthService } from '../../core/auth.service';

@Component({
  standalone: true,
  imports: [FormsModule],
  template: `
    <main class="container min-vh-100 d-flex align-items-center justify-content-center py-5">
      <section class="card shadow-sm w-100" style="max-width: 32rem" aria-labelledby="change-title">
        <div class="card-body p-4 p-md-5">
          <p class="text-primary text-uppercase small fw-semibold mb-2">NexaLink</p>
          <h1 id="change-title" class="h3">Change your password</h1>
          <p class="text-body-secondary">Set a new password to continue.</p>
          @if (error()) { <div class="alert alert-danger" role="alert">{{ error() }}</div> }
          <form (ngSubmit)="submit()" #form="ngForm">
            <div class="mb-3"><label for="current" class="form-label">Current password</label>
              <input id="current" name="current" type="password" autocomplete="current-password" class="form-control" required [(ngModel)]="currentPassword"></div>
            <div class="mb-3"><label for="new" class="form-label">New password</label>
              <input id="new" name="new" type="password" autocomplete="new-password" class="form-control" required [(ngModel)]="newPassword"></div>
            <div class="mb-4"><label for="confirm" class="form-label">Confirm new password</label>
              <input id="confirm" name="confirm" type="password" autocomplete="new-password" class="form-control" required [(ngModel)]="confirmation"></div>
            <button class="btn btn-primary w-100" [disabled]="form.invalid || busy()" type="submit">Update password</button>
          </form>
          <button class="btn btn-link px-0 mt-3" type="button" (click)="logout()">Sign out</button>
        </div>
      </section>
    </main>`
})
export class ChangePasswordComponent {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  currentPassword = '';
  newPassword = '';
  confirmation = '';
  readonly busy = signal(false);
  readonly error = signal('');

  async submit(): Promise<void> {
    if (this.newPassword !== this.confirmation) { this.error.set('The new passwords do not match.'); return; }
    this.busy.set(true);
    this.error.set('');
    try {
      await this.auth.changePassword(this.currentPassword, this.newPassword);
      this.currentPassword = this.newPassword = this.confirmation = '';
      await this.router.navigateByUrl('/');
    } catch (error: unknown) {
      this.error.set(error instanceof HttpErrorResponse && error.error?.detail
        ? error.error.detail : 'The password could not be changed. Check your current password and try again.');
    } finally { this.busy.set(false); }
  }

  async logout(): Promise<void> { await this.auth.logout(); await this.router.navigateByUrl('/login'); }
}

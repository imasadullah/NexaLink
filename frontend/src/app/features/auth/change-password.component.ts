import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { HttpErrorResponse } from '@angular/common/http';
import { AuthService } from '../../core/auth.service';
import { FormFieldComponent } from '../../shared/form-field.component';

@Component({
  standalone: true,
  imports: [FormsModule, FormFieldComponent],
  template: `
    <main class="container-fluid min-vh-100 d-flex align-items-center justify-content-center bg-body-tertiary py-5">
      <div class="row justify-content-center w-100">
        <div class="col-12 col-sm-10 col-md-8 col-lg-6 col-xl-5">
          <p class="text-center text-primary fw-bold fs-4 mb-3">NexaLink</p>
          <section class="card border-0 shadow-sm" aria-labelledby="change-title">
            <div class="card-body p-4 p-md-5">
              <h1 id="change-title" class="h3 mb-2">Change your password</h1>
              <p class="text-body-secondary mb-4">Set a new password to continue.</p>
              @if (error()) {
                <div class="alert alert-danger" role="alert" aria-live="assertive">{{ error() }}</div>
              }
              <form (ngSubmit)="submit()" #form="ngForm" novalidate>
                <app-form-field label="Current password" controlId="current-password" [required]="true"
                  [error]="currentControl.invalid && (currentControl.touched || form.submitted) ? 'Enter your current password.' : ''">
                  <input id="current-password" name="currentPassword" type="password" autocomplete="current-password"
                    class="form-control" required [(ngModel)]="currentPassword" #currentControl="ngModel">
                </app-form-field>
                <div class="mt-3">
                  <app-form-field label="New password" controlId="new-password" [required]="true"
                    hint="Use at least 8 characters. Avoid common passwords and your username. Your last 3 passwords cannot be reused."
                    [error]="newControl.invalid && (newControl.touched || form.submitted) ? 'Enter a new password.' : ''">
                    <input id="new-password" name="newPassword" type="password" autocomplete="new-password"
                      class="form-control" required [(ngModel)]="newPassword" #newControl="ngModel">
                  </app-form-field>
                </div>
                <div class="mt-3">
                  <app-form-field label="Confirm new password" controlId="confirm-password" [required]="true"
                    [error]="confirmControl.invalid && (confirmControl.touched || form.submitted) ? 'Confirm your new password.' : passwordsMatch() ? '' : 'The new passwords do not match.'">
                    <input id="confirm-password" name="confirmation" type="password" autocomplete="new-password"
                      class="form-control" required [(ngModel)]="confirmation" #confirmControl="ngModel">
                  </app-form-field>
                </div>
                <button class="btn btn-primary w-100 mt-4" [disabled]="form.invalid || !passwordsMatch() || busy()"
                  [attr.aria-busy]="busy()" type="submit">
                  @if (busy()) {
                    <span class="spinner-border spinner-border-sm me-2" aria-hidden="true"></span>
                    Updating password…
                  } @else {
                    Update password
                  }
                </button>
              </form>
              <button class="btn btn-link px-0 mt-3" type="button" (click)="logout()">Sign out</button>
            </div>
          </section>
        </div>
      </div>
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

  passwordsMatch(): boolean { return this.newPassword === this.confirmation; }

  async submit(): Promise<void> {
    if (!this.passwordsMatch()) return;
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

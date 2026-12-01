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
        <div class="col-12 col-sm-10 col-md-7 col-lg-5 col-xl-4">
          <p class="text-center text-primary fw-bold fs-4 mb-3">NexaLink</p>
          <section class="card border-0 shadow-sm" aria-labelledby="login-title">
            <div class="card-body p-4 p-md-5">
              <h1 id="login-title" class="h3 mb-4">Sign in</h1>
              @if (error()) {
                <div class="alert alert-danger" role="alert" aria-live="assertive">{{ error() }}</div>
              }
              <form (ngSubmit)="submit()" #form="ngForm" novalidate>
                <app-form-field label="Username" controlId="username" [required]="true"
                  [error]="usernameControl.invalid && (usernameControl.touched || form.submitted) ? 'Enter your username.' : ''">
                  <input id="username" name="username" class="form-control" autocomplete="username"
                    required [(ngModel)]="username" #usernameControl="ngModel">
                </app-form-field>
                <div class="mt-3">
                  <app-form-field label="Password" controlId="password" [required]="true"
                    [error]="passwordControl.invalid && (passwordControl.touched || form.submitted) ? 'Enter your password.' : ''">
                    <input id="password" name="password" type="password" class="form-control"
                      autocomplete="current-password" required [(ngModel)]="password" #passwordControl="ngModel">
                  </app-form-field>
                </div>
                <button class="btn btn-primary w-100 mt-4" type="submit"
                  [disabled]="form.invalid || busy()" [attr.aria-busy]="busy()">
                  @if (busy()) {
                    <span class="spinner-border spinner-border-sm me-2" aria-hidden="true"></span>
                    Signing in…
                  } @else {
                    Sign in
                  }
                </button>
              </form>
            </div>
          </section>
        </div>
      </div>
    </main>`
})
export class LoginComponent {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  username = '';
  password = '';
  readonly busy = signal(false);
  readonly error = signal('');

  async submit(): Promise<void> {
    this.busy.set(true);
    this.error.set('');
    try {
      const profile = await this.auth.login(this.username, this.password);
      this.password = '';
      await this.router.navigateByUrl(profile.mustChangePassword ? '/change-password' : '/');
    } catch (error: unknown) {
      const code = error instanceof HttpErrorResponse ? error.error?.errorCode : undefined;
      this.error.set(code === 'AUTH_ACCOUNT_LOCKED'
        ? 'This account is temporarily locked. Try again later.'
        : 'Username or password incorrect.');
    } finally { this.busy.set(false); }
  }
}

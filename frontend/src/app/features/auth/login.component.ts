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
      <section class="card shadow-sm w-100" style="max-width: 28rem" aria-labelledby="login-title">
        <div class="card-body p-4 p-md-5">
          <p class="text-primary text-uppercase small fw-semibold mb-2">NexaLink</p>
          <h1 id="login-title" class="h3 mb-4">Sign in</h1>
          @if (error()) { <div class="alert alert-danger" role="alert">{{ error() }}</div> }
          <form (ngSubmit)="submit()" #form="ngForm">
            <div class="mb-3"><label for="username" class="form-label">Username</label>
              <input id="username" name="username" class="form-control" autocomplete="username" required [(ngModel)]="username"></div>
            <div class="mb-4"><label for="password" class="form-label">Password</label>
              <input id="password" name="password" type="password" class="form-control" autocomplete="current-password" required [(ngModel)]="password"></div>
            <button class="btn btn-primary w-100" type="submit" [disabled]="form.invalid || busy()">
              {{ busy() ? 'Signing in…' : 'Sign in' }}
            </button>
          </form>
        </div>
      </section>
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

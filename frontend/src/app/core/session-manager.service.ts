import { Injectable, computed, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { Router } from '@angular/router';
import { AuthService } from './auth.service';

interface SessionStatus {
  idleSecondsRemaining: number;
  absoluteSecondsRemaining: number;
  idleExpiresAt: string;
  absoluteExpiresAt: string;
}

const API = '/api/v1/auth';
const POLL_INTERVAL_MS = 15_000;
const COUNTDOWN_INTERVAL_MS = 1_000;
const WARNING_WINDOW_SECONDS = 60;

@Injectable({ providedIn: 'root' })
export class SessionManager {
  readonly warning = signal(false);
  readonly busy = signal(false);
  readonly secondsRemaining = signal(0);
  readonly warningVisible = computed(() => this.warning() && !!this.auth.profile());
  private timer?: ReturnType<typeof setInterval>;
  private countdownTimer?: ReturnType<typeof setInterval>;

  constructor(private readonly http: HttpClient, private readonly auth: AuthService, private readonly router: Router) {}

  start(): void {
    if (this.timer) return;
    void this.poll();
    this.timer = setInterval(() => void this.poll(), POLL_INTERVAL_MS);
    this.countdownTimer = setInterval(() => this.tick(), COUNTDOWN_INTERVAL_MS);
  }

  async continueSession(): Promise<void> {
    if (this.busy()) return;
    this.busy.set(true);
    try {
      const profile = await firstValueFrom(this.http.get<ReturnType<AuthService['profile']>>(`${API}/me`));
      if (profile) this.auth.accept(profile);
      this.warning.set(false);
      await this.poll();
    } catch {
      await this.expire();
    } finally {
      this.busy.set(false);
    }
  }

  async expire(): Promise<void> {
    this.warning.set(false);
    await this.auth.endSession();
    await this.router.navigateByUrl('/login', { replaceUrl: true });
  }

  private async poll(): Promise<void> {
    if (!this.auth.profile()) {
      this.warning.set(false);
      return;
    }
    try {
      const status = await firstValueFrom(this.http.get<SessionStatus>(`${API}/session`));
      const remaining = Math.min(status.idleSecondsRemaining, status.absoluteSecondsRemaining);
      this.secondsRemaining.set(remaining);
      if (remaining <= 0) await this.expire();
      else this.warning.set(remaining <= WARNING_WINDOW_SECONDS);
    } catch {
      // Transient service failures leave the current session and form state intact.
    }
  }

  private tick(): void {
    if (!this.auth.profile() || this.secondsRemaining() <= 0) return;
    const remaining = Math.max(0, this.secondsRemaining() - 1);
    this.secondsRemaining.set(remaining);
    this.warning.set(remaining <= WARNING_WINDOW_SECONDS);
    if (remaining === 0) void this.expire();
  }
}

import { Injectable, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';
import { AuthProfile } from './auth.models';

const API = '/api/v1/auth';

@Injectable({ providedIn: 'root' })
export class AuthService {
  readonly profile = signal<AuthProfile | null>(null);
  private loaded = false;
  private loading?: Promise<AuthProfile | null>;

  constructor(private readonly http: HttpClient) {}

  async initialize(): Promise<AuthProfile | null> {
    if (this.loaded) return this.profile();
    if (this.loading) return this.loading;
    this.loading = firstValueFrom(this.http.get<AuthProfile>(`${API}/me`))
      .then(profile => { this.setProfile(profile); return profile; })
      .catch(() => { this.setProfile(null); return null; })
      .finally(() => { this.loading = undefined; });
    return this.loading;
  }

  async login(username: string, password: string): Promise<AuthProfile> {
    const profile = await firstValueFrom(this.http.post<AuthProfile>(`${API}/login`, { username, password }));
    this.setProfile(profile);
    return profile;
  }

  async changePassword(currentPassword: string, newPassword: string): Promise<void> {
    await firstValueFrom(this.http.post<void>(`${API}/change-password`, { currentPassword, newPassword }));
    const profile = this.profile();
    if (profile) this.setProfile({ ...profile, mustChangePassword: false });
  }

  async logout(): Promise<void> {
    try { await firstValueFrom(this.http.post<void>(`${API}/logout`, {})); }
    finally { this.setProfile(null); }
  }

  hasPermission(code: string): boolean {
    return this.profile()?.permissions.some(grant => grant.code === code) ?? false;
  }

  clear(): void { this.setProfile(null); }

  private setProfile(profile: AuthProfile | null): void {
    this.profile.set(profile);
    this.loaded = true;
  }
}

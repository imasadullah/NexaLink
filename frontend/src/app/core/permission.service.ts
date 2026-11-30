import { Injectable, computed, inject } from '@angular/core';
import { AuthService } from './auth.service';

@Injectable({ providedIn: 'root' })
export class PermissionService {
  private readonly auth = inject(AuthService);
  readonly permissions = computed(() => this.auth.profile()?.permissions ?? []);

  has(code: string): boolean { return this.auth.hasPermission(code); }
  scope(code: string): string | null { return this.permissions().find(grant => grant.code === code)?.scope ?? null; }
}

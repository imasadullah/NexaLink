import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthService } from './auth.service';
import { PermissionService } from './permission.service';

export const authGuard: CanActivateFn = async (route, state) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  const permissions = inject(PermissionService);
  const profile = await auth.initialize();
  if (!profile) return state.url === '/login' ? true : router.createUrlTree(['/login']);

  const path = state.url.split('?')[0];
  if (profile.mustChangePassword && path !== '/change-password' && path !== '/logout') {
    return router.createUrlTree(['/change-password']);
  }
  if (!profile.mustChangePassword && path === '/login') return router.createUrlTree(['/']);
  const permission = route.data['permission'] as string | undefined;
  return permission && !permissions.has(permission)
    ? router.createUrlTree(['/not-permitted']) : true;
};

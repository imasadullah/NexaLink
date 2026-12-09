import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { Router } from '@angular/router';
import { AuthService } from './auth.service';

export const errorInterceptor: HttpInterceptorFn = (request, next) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  return next(request).pipe(catchError((error: unknown) => {
    const errorCode = error instanceof HttpErrorResponse ? error.error?.errorCode : undefined;
    if (error instanceof HttpErrorResponse && error.status === 401 &&
        ['AUTH_SESSION_EXPIRED', 'AUTH_SUPERSEDED', 'AUTHENTICATION_REQUIRED'].includes(errorCode ?? '') &&
        !request.url.endsWith('/auth/login')) {
      auth.clear();
      void router.navigateByUrl('/login', { replaceUrl: true });
    }
    if (error instanceof HttpErrorResponse && error.status === 403 && error.error?.errorCode === 'AUTH_PASSWORD_CHANGE_REQUIRED') {
      void router.navigateByUrl('/change-password');
    }
    return throwError(() => error);
  }));
};

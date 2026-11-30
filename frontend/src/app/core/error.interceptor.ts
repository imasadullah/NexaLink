import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, throwError } from 'rxjs';
import { Router } from '@angular/router';
import { AuthService } from './auth.service';

export const errorInterceptor: HttpInterceptorFn = (request, next) => {
  const auth = inject(AuthService);
  const router = inject(Router);
  return next(request).pipe(catchError((error: unknown) => {
    if (error instanceof HttpErrorResponse && error.status === 401 && !request.url.endsWith('/auth/login')) {
      auth.clear();
      void router.navigateByUrl('/login', { replaceUrl: true });
    }
    if (error instanceof HttpErrorResponse && error.status === 403 && error.error?.errorCode === 'AUTH_PASSWORD_CHANGE_REQUIRED') {
      void router.navigateByUrl('/change-password');
    }
    return throwError(() => error);
  }));
};

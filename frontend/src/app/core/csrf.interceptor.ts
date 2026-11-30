import { HttpErrorResponse, HttpEvent, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Observable, catchError, of, switchMap, throwError } from 'rxjs';
import { HttpClient } from '@angular/common/http';

let csrfToken: string | null = null;
const safeMethods = new Set(['GET', 'HEAD', 'OPTIONS']);
const csrfPath = '/api/v1/auth/csrf';

function refreshToken(http: HttpClient): Observable<{ csrfToken: string }> {
  return http.get<{ csrfToken: string }>(csrfPath, { withCredentials: true });
}

export const csrfInterceptor: HttpInterceptorFn = (request, next) => {
  const http = inject(HttpClient);
  const secured = request.clone({ withCredentials: true });
  if (safeMethods.has(request.method.toUpperCase()) || request.url.endsWith(csrfPath)) return next(secured);

  const send = (token: string, retry: boolean): Observable<HttpEvent<unknown>> => next(secured.clone({ setHeaders: { 'X-CSRF-Token': token } })).pipe(
    catchError((error: unknown) => {
      const csrfRejected = error instanceof HttpErrorResponse && error.status === 403 && error.error?.errorCode === 'CSRF_INVALID';
      if (!retry || !csrfRejected) return throwError(() => error);
      csrfToken = null;
      return refreshToken(http).pipe(switchMap(result => {
        csrfToken = result.csrfToken;
        return send(result.csrfToken, false);
      }));
    })
  );

  return (csrfToken ? of({ csrfToken }) : refreshToken(http)).pipe(switchMap(result => {
    csrfToken = result.csrfToken;
    return send(result.csrfToken, true);
  }));
};

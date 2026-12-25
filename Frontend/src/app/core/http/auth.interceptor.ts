import { inject } from '@angular/core';
import { HttpContextToken, HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { catchError, of, switchMap, throwError } from 'rxjs';
import { AuthService } from '../auth/auth.service';
import { API_BASE_URL } from '../config/api-base-url';

const RETRIED = new HttpContextToken<boolean>(() => false);
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  const base = inject(API_BASE_URL);
  if (!request.url.startsWith(base + '/api/') || request.url.startsWith(base + '/api/auth/'))
    return next(request);
  const auth = inject(AuthService);
  const initialToken = auth.accessToken();
  const initialVersion = auth.sessionVersion;
  const authenticated = initialToken
    ? request.clone({ setHeaders: { Authorization: 'Bearer ' + initialToken } })
    : request;
  return next(authenticated).pipe(
    catchError((error) => {
      if (
        !(error instanceof HttpErrorResponse) ||
        error.status !== 401 ||
        request.context.get(RETRIED)
      )
        return throwError(() => error);
      if (auth.sessionVersion !== initialVersion) return throwError(() => error);
      const currentToken = auth.accessToken();
      const renewed =
        currentToken && currentToken !== initialToken ? of(currentToken) : auth.refresh();
      return renewed.pipe(
        catchError((refreshError) => {
          if (
            auth.sessionVersion === initialVersion ||
            (auth.sessionVersion === initialVersion + 1 && auth.sessionExpired())
          )
            auth.expireSession();
          return throwError(() => refreshError);
        }),
        switchMap((token) =>
          next(
            request.clone({
              context: request.context.set(RETRIED, true),
              setHeaders: { Authorization: 'Bearer ' + token },
            }),
          ).pipe(
            catchError((retryError) => {
              if (
                retryError instanceof HttpErrorResponse &&
                retryError.status === 401 &&
                auth.sessionVersion === initialVersion
              )
                auth.expireSession();
              return throwError(() => retryError);
            }),
          ),
        ),
      );
    }),
  );
};

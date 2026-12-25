import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { map } from 'rxjs';
import { AuthService } from './auth.service';

export function safeReturnUrl(value: string | null): string {
  return value &&
    value.startsWith('/') &&
    !value.startsWith('//') &&
    !value.includes('\\') &&
    !/^\/(connexion|inscription)([/?#]|$)/.test(value)
    ? value
    : '/';
}
export const authGuard: CanActivateFn = (_route, state) => {
  const auth = inject(AuthService),
    router = inject(Router);
  return auth.ensureSession().pipe(
    map((authenticated) =>
      authenticated
        ? true
        : router.createUrlTree(['/connexion'], {
            queryParams: {
              retour: state.url,
              session: auth.sessionExpired() ? 'expiree' : undefined,
            },
          }),
    ),
  );
};
export const guestGuard: CanActivateFn = () => {
  const auth = inject(AuthService),
    router = inject(Router);
  return auth
    .ensureSession()
    .pipe(map((authenticated) => (authenticated ? router.createUrlTree(['/']) : true)));
};

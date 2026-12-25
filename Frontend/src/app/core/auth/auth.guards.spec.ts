import { TestBed } from '@angular/core/testing';
import {
  ActivatedRouteSnapshot,
  Router,
  RouterStateSnapshot,
  UrlTree,
  provideRouter,
} from '@angular/router';
import { Observable, firstValueFrom, of } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthService } from './auth.service';
import { authGuard, guestGuard, safeReturnUrl } from './auth.guards';
describe('Gardes de session', () => {
  const session = { ensureSession: vi.fn(), sessionExpired: () => false };
  beforeEach(() =>
    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: AuthService, useValue: session }],
    }),
  );
  it('renvoie vers la connexion avec le chemin demandé', async () => {
    session.ensureSession.mockReturnValue(of(false));
    const result = TestBed.runInInjectionContext(() =>
      authGuard({} as ActivatedRouteSnapshot, { url: '/projets/7/finance' } as RouterStateSnapshot),
    );
    const tree = await firstValueFrom(result as Observable<UrlTree>);
    expect(tree.queryParams['retour']).toBe('/projets/7/finance');
    expect(TestBed.inject(Router).serializeUrl(tree)).toContain('/connexion?');
  });
  it('autorise une session restaurée', async () => {
    session.ensureSession.mockReturnValue(of(true));
    const result = TestBed.runInInjectionContext(() =>
      authGuard({} as ActivatedRouteSnapshot, { url: '/' } as RouterStateSnapshot),
    );
    expect(await firstValueFrom(result as Observable<boolean>)).toBe(true);
  });
  it('renvoie un compte déjà connecté vers l’accueil', async () => {
    session.ensureSession.mockReturnValue(of(true));
    const result = TestBed.runInInjectionContext(() =>
      guestGuard({} as ActivatedRouteSnapshot, {} as RouterStateSnapshot),
    );
    expect(
      TestBed.inject(Router).serializeUrl(await firstValueFrom(result as Observable<UrlTree>)),
    ).toBe('/');
  });
  it('refuse les destinations externes et les boucles de connexion', () => {
    for (const value of [
      null,
      '//example.test',
      'https://example.test',
      '/\\example.test',
      '/connexion',
      '/inscription?retour=/',
    ])
      expect(safeReturnUrl(value)).toBe('/');
    expect(safeReturnUrl('/projets/7/feuille-de-route')).toBe('/projets/7/feuille-de-route');
  });
});

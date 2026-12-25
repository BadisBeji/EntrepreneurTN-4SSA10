import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { AuthService } from './auth.service';
import { TokenStorage } from './token-storage';
import { testTokens } from '../../testing/fixtures';

describe('AuthService', () => {
  let auth: AuthService, http: HttpTestingController, storage: TokenStorage;
  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    auth = TestBed.inject(AuthService);
    http = TestBed.inject(HttpTestingController);
    storage = TestBed.inject(TokenStorage);
  });
  afterEach(() => {
    http.verify();
    sessionStorage.clear();
  });
  it('conserve le jeton d’accès en mémoire et seulement le refresh dans sessionStorage', () => {
    const tokens = testTokens();
    auth.login({ email: 'sarra@exemple.tn', password: 'test-password' }).subscribe();
    const request = http.expectOne('http://localhost:8888/api/auth/login');
    expect(request.request.method).toBe('POST');
    request.flush(tokens);
    expect(auth.accessToken()).toBe(tokens.accessToken);
    expect(auth.displayName()).toBe('Sarra Ben Ali');
    expect(storage.get()).toBe(tokens.refreshToken);
    expect(Object.values(sessionStorage)).not.toContain(tokens.accessToken);
    auth.clearSession();
    expect(auth.accessToken()).toBeNull();
    expect(storage.get()).toBeNull();
  });
  it('partage un refresh simultané puis permet un renouvellement ultérieur', () => {
    storage.set('refresh-old');
    const values: string[] = [];
    auth.refresh().subscribe((value) => values.push(value));
    auth.refresh().subscribe((value) => values.push(value));
    const request = http.expectOne('http://localhost:8888/api/auth/refresh');
    expect(request.request.body).toEqual({ refreshToken: 'refresh-old' });
    request.flush(testTokens('two'));
    expect(values).toEqual([testTokens('two').accessToken, testTokens('two').accessToken]);
    expect(storage.get()).toBe('refresh-two');
    auth.refresh().subscribe();
    http.expectOne('http://localhost:8888/api/auth/refresh').flush(testTokens('three'));
    expect(storage.get()).toBe('refresh-three');
  });
  it('restaure une seule fois la session pour plusieurs gardes simultanés', () => {
    storage.set('restore');
    const results: boolean[] = [];
    auth.ensureSession().subscribe((value) => results.push(value));
    auth.ensureSession().subscribe((value) => results.push(value));
    http.expectOne('http://localhost:8888/api/auth/refresh').flush(testTokens());
    expect(results).toEqual([true, true]);
    auth.ensureSession().subscribe((value) => expect(value).toBe(true));
    http.expectNone('http://localhost:8888/api/auth/refresh');
  });
  it('ne restaure pas une session fermée pendant le refresh', () => {
    storage.set('restore');
    let failed = false;
    auth.refresh().subscribe({
      error: () => {
        failed = true;
      },
    });
    auth.clearSession();
    http.expectOne('http://localhost:8888/api/auth/refresh').flush(testTokens());
    expect(failed).toBe(true);
    expect(auth.isAuthenticated()).toBe(false);
    expect(storage.get()).toBeNull();
  });
  it('efface la session quand le refresh est refusé', () => {
    storage.set('expired');
    auth.refresh().subscribe({ error: () => undefined });
    http
      .expectOne('http://localhost:8888/api/auth/refresh')
      .flush({}, { status: 401, statusText: 'Unauthorized' });
    expect(storage.get()).toBeNull();
    expect(auth.isAuthenticated()).toBe(false);
  });
  it('reste déconnecté quand aucun refresh n’est disponible', () => {
    auth.ensureSession().subscribe((value) => expect(value).toBe(false));
    http.expectNone('http://localhost:8888/api/auth/refresh');
  });
});

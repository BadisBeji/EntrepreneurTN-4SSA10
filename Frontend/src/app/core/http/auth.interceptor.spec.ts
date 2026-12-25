import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthService } from '../auth/auth.service';
import { TokenStorage } from '../auth/token-storage';
import { testTokens } from '../../testing/fixtures';
import { authInterceptor } from './auth.interceptor';
import { errorInterceptor } from './error.interceptor';
import { ApiError } from './api-error';
const BASE = 'http://localhost:8888';
describe('Intercepteurs HTTP', () => {
  let client: HttpClient, http: HttpTestingController, auth: AuthService;
  beforeEach(() => {
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([errorInterceptor, authInterceptor])),
        provideHttpClientTesting(),
        provideRouter([]),
      ],
    });
    client = TestBed.inject(HttpClient);
    http = TestBed.inject(HttpTestingController);
    auth = TestBed.inject(AuthService);
    vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
  });
  afterEach(() => {
    http.verify();
    sessionStorage.clear();
    vi.restoreAllMocks();
  });
  function login(): void {
    auth.login({ email: 'sarra@exemple.tn', password: 'test-password' }).subscribe();
    http.expectOne(BASE + '/api/auth/login').flush(testTokens('old'));
  }
  it('ajoute le Bearer uniquement aux API de la Gateway', () => {
    login();
    client.get(BASE + '/api/projects').subscribe();
    const api = http.expectOne(BASE + '/api/projects');
    expect(api.request.headers.get('Authorization')).toBe(
      'Bearer ' + testTokens('old').accessToken,
    );
    api.flush([]);
    for (const url of [
      'https://example.test/api/projects',
      'http://localhost:8888.example.test/api/projects',
    ]) {
      client.get(url).subscribe();
      const external = http.expectOne(url);
      expect(external.request.headers.has('Authorization')).toBe(false);
      external.flush({});
    }
  });
  it('partage un seul refresh entre deux réponses 401 simultanées', () => {
    login();
    let completed = 0;
    client.get(BASE + '/api/projects').subscribe(() => completed++);
    client.get(BASE + '/api/users/me').subscribe(() => completed++);
    http.expectOne(BASE + '/api/projects').flush({}, { status: 401, statusText: 'Unauthorized' });
    http.expectOne(BASE + '/api/users/me').flush({}, { status: 401, statusText: 'Unauthorized' });
    http.expectOne(BASE + '/api/auth/refresh').flush(testTokens('new'));
    for (const url of [BASE + '/api/projects', BASE + '/api/users/me']) {
      const retry = http.expectOne(url);
      expect(retry.request.headers.get('Authorization')).toBe(
        'Bearer ' + testTokens('new').accessToken,
      );
      retry.flush({});
    }
    expect(completed).toBe(2);
    http.expectNone(BASE + '/api/auth/refresh');
  });
  it('réutilise le jeton déjà renouvelé pour une réponse 401 arrivée tardivement', () => {
    login();
    client.get(BASE + '/api/projects').subscribe();
    client.get(BASE + '/api/users/me').subscribe();
    const later = http.expectOne(BASE + '/api/users/me');
    http.expectOne(BASE + '/api/projects').flush({}, { status: 401, statusText: 'Unauthorized' });
    http.expectOne(BASE + '/api/auth/refresh').flush(testTokens('new'));
    http.expectOne(BASE + '/api/projects').flush([]);
    later.flush({}, { status: 401, statusText: 'Unauthorized' });
    http.expectOne(BASE + '/api/users/me').flush({});
    http.expectNone(BASE + '/api/auth/refresh');
  });
  it('s’arrête après un seul rejeu refusé et ferme la session', () => {
    login();
    let received: unknown;
    client.get(BASE + '/api/projects').subscribe({
      error: (error) => {
        received = error;
      },
    });
    http.expectOne(BASE + '/api/projects').flush({}, { status: 401, statusText: 'Unauthorized' });
    http.expectOne(BASE + '/api/auth/refresh').flush(testTokens('new'));
    http.expectOne(BASE + '/api/projects').flush({}, { status: 401, statusText: 'Unauthorized' });
    expect(received).toBeInstanceOf(ApiError);
    expect(auth.isAuthenticated()).toBe(false);
    expect(TestBed.inject(Router).navigate).toHaveBeenCalledWith(['/connexion'], {
      queryParams: { session: 'expiree' },
    });
    http.expectNone(BASE + '/api/auth/refresh');
  });
  it('ne tente aucun refresh pour un mauvais mot de passe', () => {
    TestBed.inject(TokenStorage).set('existing-refresh');
    auth
      .login({ email: 'sarra@exemple.tn', password: 'wrong' })
      .subscribe({ error: (error) => expect(error.status).toBe(401) });
    http.expectOne(BASE + '/api/auth/login').flush({}, { status: 401, statusText: 'Unauthorized' });
    http.expectNone(BASE + '/api/auth/refresh');
    expect(TestBed.inject(Router).navigate).not.toHaveBeenCalled();
  });
  it('traduit une indisponibilité sans déconnecter une session valide', () => {
    login();
    let message = '';
    client.get(BASE + '/api/projects').subscribe({
      error: (error) => {
        message = error.message;
      },
    });
    http
      .expectOne(BASE + '/api/projects')
      .flush(
        { detail: 'internal load balancer details' },
        { status: 503, statusText: 'Unavailable' },
      );
    expect(message).toContain('temporairement indisponible');
    expect(message).not.toContain('load balancer');
    expect(auth.isAuthenticated()).toBe(true);
    http.expectNone(BASE + '/api/auth/refresh');
  });
  it('ne rejoue pas la requête d’une ancienne session après une nouvelle connexion', () => {
    login();
    client.get(BASE + '/api/projects').subscribe({ error: () => undefined });
    const previous = http.expectOne(BASE + '/api/projects');
    auth.clearSession();
    auth.login({ email: 'autre@exemple.tn', password: 'test-password' }).subscribe();
    http.expectOne(BASE + '/api/auth/login').flush(testTokens('other-account'));
    previous.flush({}, { status: 401, statusText: 'Unauthorized' });
    http.expectNone(BASE + '/api/auth/refresh');
    expect(auth.accessToken()).toBe(testTokens('other-account').accessToken);
  });
  it('ne ferme pas une nouvelle session quand un ancien refresh se termine', () => {
    login();
    client.get(BASE + '/api/projects').subscribe({ error: () => undefined });
    http.expectOne(BASE + '/api/projects').flush({}, { status: 401, statusText: 'Unauthorized' });
    const previousRefresh = http.expectOne(BASE + '/api/auth/refresh');
    auth.clearSession();
    auth.login({ email: 'autre@exemple.tn', password: 'test-password' }).subscribe();
    http.expectOne(BASE + '/api/auth/login').flush(testTokens('other-account'));
    previousRefresh.flush(testTokens('obsolete'));
    expect(auth.accessToken()).toBe(testTokens('other-account').accessToken);
    expect(TestBed.inject(Router).navigate).not.toHaveBeenCalled();
  });
});

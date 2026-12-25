import { computed, inject, Injectable, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { catchError, finalize, map, Observable, of, shareReplay, tap, throwError } from 'rxjs';
import { API_BASE_URL } from '../config/api-base-url';
import { ApiError } from '../http/api-error';
import {
  LoginRequest,
  RegisterRequest,
  TokenClaims,
  TokenResponse,
  UserResponse,
} from './auth.models';
import { TokenStorage } from './token-storage';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly base = inject(API_BASE_URL);
  private readonly storage = inject(TokenStorage);
  private readonly router = inject(Router);
  private readonly token = signal<string | null>(null);
  private readonly expiredState = signal(false);
  private refreshRequest?: Observable<string>;
  private restoreRequest?: Observable<boolean>;
  private initialized = false;
  private revision = 0;
  readonly accessToken = this.token.asReadonly();
  readonly sessionExpired = this.expiredState.asReadonly();
  get sessionVersion(): number {
    return this.revision;
  }
  readonly claims = computed<TokenClaims | null>(() => {
    const token = this.token();
    if (!token) return null;
    try {
      const payload = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
      return JSON.parse(
        new TextDecoder().decode(Uint8Array.from(atob(payload), (char) => char.charCodeAt(0))),
      ) as TokenClaims;
    } catch {
      return null;
    }
  });
  readonly isAuthenticated = computed(() => !!this.token());
  readonly isAdmin = computed(() => this.claims()?.realm_access?.roles?.includes('ADMIN') ?? false);
  readonly displayName = computed(
    () =>
      this.claims()?.name ||
      this.claims()?.preferred_username ||
      this.claims()?.email ||
      'Mon compte',
  );
  readonly initials = computed(() =>
    this.displayName()
      .split(/\s+/)
      .filter(Boolean)
      .slice(0, 2)
      .map((word) => word[0])
      .join('')
      .toUpperCase(),
  );

  login(request: LoginRequest): Observable<TokenResponse> {
    const revision = ++this.revision;
    return this.http.post<TokenResponse>(this.base + '/api/auth/login', request).pipe(
      tap((tokens) => {
        if (revision === this.revision) this.accept(tokens);
      }),
    );
  }
  register(request: RegisterRequest): Observable<UserResponse> {
    return this.http.post<UserResponse>(this.base + '/api/auth/register', request);
  }
  refresh(): Observable<string> {
    if (this.refreshRequest) return this.refreshRequest;
    const refreshToken = this.storage.get();
    if (!refreshToken)
      return throwError(() => new ApiError(401, 'Votre session a expiré. Reconnectez-vous.'));
    const revision = this.revision;
    const request = this.http
      .post<TokenResponse>(this.base + '/api/auth/refresh', { refreshToken })
      .pipe(
        map((tokens) => {
          if (revision !== this.revision) throw new ApiError(401, 'La session a été fermée.');
          this.accept(tokens);
          return tokens.accessToken;
        }),
        catchError((error) => {
          if (revision === this.revision) this.clearSession(true);
          return throwError(() => error);
        }),
        finalize(() => {
          if (this.refreshRequest === request) this.refreshRequest = undefined;
        }),
        shareReplay({ bufferSize: 1, refCount: false }),
      );
    this.refreshRequest = request;
    return request;
  }
  ensureSession(): Observable<boolean> {
    if (this.initialized) return of(this.isAuthenticated());
    if (!this.storage.get()) {
      this.initialized = true;
      return of(false);
    }
    this.restoreRequest ??= this.refresh().pipe(
      map(() => true),
      catchError(() => of(false)),
      finalize(() => {
        this.initialized = true;
        this.restoreRequest = undefined;
      }),
      shareReplay({ bufferSize: 1, refCount: false }),
    );
    return this.restoreRequest;
  }
  clearSession(expired = false): void {
    this.revision++;
    this.token.set(null);
    this.storage.clear();
    this.expiredState.set(expired);
    this.initialized = true;
  }
  logout(): void {
    this.clearSession();
    void this.router.navigate(['/connexion']);
  }
  expireSession(): void {
    this.clearSession(true);
    void this.router.navigate(['/connexion'], { queryParams: { session: 'expiree' } });
  }
  private accept(tokens: TokenResponse): void {
    this.expiredState.set(false);
    this.token.set(tokens.accessToken);
    this.storage.set(tokens.refreshToken);
    this.initialized = true;
  }
}

import { Injectable } from '@angular/core';
@Injectable({ providedIn: 'root' })
export class TokenStorage {
  private readonly key = 'entrepreneurtn.refreshToken';
  get(): string | null {
    try {
      return sessionStorage.getItem(this.key);
    } catch {
      return null;
    }
  }
  set(token: string): void {
    try {
      sessionStorage.setItem(this.key, token);
    } catch {
      /* La session reste utilisable dans cet onglet. */
    }
  }
  clear(): void {
    try {
      sessionStorage.removeItem(this.key);
    } catch {
      /* Stockage indisponible. */
    }
  }
}

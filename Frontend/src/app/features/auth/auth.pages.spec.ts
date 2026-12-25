import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AuthService } from '../../core/auth/auth.service';
import { ApiError } from '../../core/http/api-error';
import { TEST_USER, testTokens } from '../../testing/fixtures';
import { LoginPage } from './login.page';
import { RegisterPage } from './register.page';

describe('Formulaires de compte', () => {
  const auth = { login: vi.fn(), register: vi.fn(), sessionExpired: () => false };
  beforeEach(() => {
    vi.resetAllMocks();
    TestBed.configureTestingModule({
      providers: [provideRouter([]), { provide: AuthService, useValue: auth }],
    });
    vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    auth.login.mockReturnValue(of(testTokens()));
    auth.register.mockReturnValue(of(TEST_USER));
  });
  it('affiche les erreurs des champs avant toute requête de connexion', () => {
    const fixture = TestBed.createComponent(LoginPage);
    fixture.detectChanges();
    fixture.componentInstance.submit();
    fixture.detectChanges();
    expect(auth.login).not.toHaveBeenCalled();
    expect(fixture.nativeElement.textContent).toContain('Indiquez une adresse e-mail valide.');
    expect(fixture.nativeElement.querySelector('#login-email').getAttribute('aria-invalid')).toBe(
      'true',
    );
  });
  it('conserve l’e-mail après une connexion refusée et explique le problème', () => {
    auth.login.mockReturnValue(throwError(() => new ApiError(401, 'expired')));
    const fixture = TestBed.createComponent(LoginPage);
    fixture.detectChanges();
    fixture.componentInstance.form.setValue({ email: 'sarra@exemple.tn', password: 'incorrect' });
    fixture.componentInstance.submit();
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain(
      'Adresse e-mail ou mot de passe incorrect.',
    );
    expect(fixture.componentInstance.form.controls.email.value).toBe('sarra@exemple.tn');
    expect(fixture.componentInstance.pending()).toBe(false);
  });
  it('permet d’afficher puis masquer le mot de passe au clavier ou au clic', () => {
    const fixture = TestBed.createComponent(LoginPage);
    fixture.detectChanges();
    const toggle: HTMLButtonElement = fixture.nativeElement.querySelector('.password-toggle');
    toggle.click();
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('#login-password').type).toBe('text');
    expect(toggle.getAttribute('aria-pressed')).toBe('true');
    toggle.click();
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('#login-password').type).toBe('password');
  });
  it('refuse une inscription incomplète', () => {
    const fixture = TestBed.createComponent(RegisterPage);
    fixture.detectChanges();
    fixture.componentInstance.form.setValue({
      fullName: 'Sarra',
      email: 'invalide',
      password: 'court',
    });
    fixture.componentInstance.submit();
    fixture.detectChanges();
    expect(auth.register).not.toHaveBeenCalled();
    expect(fixture.nativeElement.textContent).toContain('prénom et votre nom');
  });
  it('crée le compte sans rôle choisi par le client', () => {
    const fixture = TestBed.createComponent(RegisterPage);
    fixture.detectChanges();
    const value = {
      fullName: 'Sarra Ben Ali',
      email: 'sarra@exemple.tn',
      password: 'Password#2026',
    };
    fixture.componentInstance.form.setValue(value);
    fixture.componentInstance.submit();
    expect(auth.register).toHaveBeenCalledWith(value);
    expect(TestBed.inject(Router).navigate).toHaveBeenCalledWith(['/connexion'], {
      queryParams: { inscription: 'ok', email: value.email, retour: '/' },
    });
  });
  it('explique une adresse déjà utilisée et garde le formulaire', () => {
    auth.register.mockReturnValue(throwError(() => new ApiError(409, 'conflict')));
    const fixture = TestBed.createComponent(RegisterPage);
    fixture.detectChanges();
    fixture.componentInstance.form.setValue({
      fullName: 'Sarra Ben Ali',
      email: 'sarra@exemple.tn',
      password: 'Password#2026',
    });
    fixture.componentInstance.submit();
    fixture.detectChanges();
    expect(fixture.nativeElement.textContent).toContain('Un compte existe déjà');
    expect(fixture.componentInstance.form.controls.email.value).toBe('sarra@exemple.tn');
  });
});

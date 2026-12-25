import { Component, DestroyRef, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { HlmButton } from '@ui/button';
import { HlmInput } from '@ui/input';
import { HlmLabel } from '@ui/label';
import { AuthService } from '../../core/auth/auth.service';
import { safeReturnUrl } from '../../core/auth/auth.guards';
import { ApiError, errorMessage } from '../../core/http/api-error';
import { AuthLayout } from '../../layout/auth-layout';
import { AppIcon } from '../../shared/icon';

@Component({
  selector: 'app-login-page',
  imports: [AuthLayout, ReactiveFormsModule, RouterLink, HlmButton, HlmInput, HlmLabel, AppIcon],
  templateUrl: './login.page.html',
})
export class LoginPage {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly destroyRef = inject(DestroyRef);
  readonly form = inject(FormBuilder).nonNullable.group({
    email: [
      this.route.snapshot.queryParamMap.get('email') ?? '',
      [Validators.required, Validators.email, Validators.maxLength(150)],
    ],
    password: ['', Validators.required],
  });
  readonly pending = signal(false);
  readonly showPassword = signal(false);
  readonly error = signal('');
  readonly expired =
    this.route.snapshot.queryParamMap.get('session') === 'expiree' || this.auth.sessionExpired();
  readonly registered = this.route.snapshot.queryParamMap.get('inscription') === 'ok';
  readonly returnUrl = safeReturnUrl(this.route.snapshot.queryParamMap.get('retour'));
  invalid(field: 'email' | 'password'): boolean {
    const control = this.form.controls[field];
    return control.invalid && control.touched;
  }
  submit(): void {
    if (this.pending()) return;
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    this.error.set('');
    this.pending.set(true);
    this.auth
      .login(this.form.getRawValue())
      .pipe(
        finalize(() => this.pending.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: () => {
          void this.router.navigateByUrl(this.returnUrl);
        },
        error: (error) =>
          this.error.set(
            error instanceof ApiError && error.status === 401
              ? 'Adresse e-mail ou mot de passe incorrect.'
              : errorMessage(error),
          ),
      });
  }
}

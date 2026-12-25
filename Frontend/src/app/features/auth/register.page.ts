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
  selector: 'app-register-page',
  imports: [AuthLayout, ReactiveFormsModule, RouterLink, HlmButton, HlmInput, HlmLabel, AppIcon],
  templateUrl: './register.page.html',
})
export class RegisterPage {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  readonly returnUrl = safeReturnUrl(inject(ActivatedRoute).snapshot.queryParamMap.get('retour'));
  readonly form = inject(FormBuilder).nonNullable.group({
    fullName: [
      '',
      [Validators.required, Validators.maxLength(150), Validators.pattern(/\S+\s+\S.*/)],
    ],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(150)]],
    password: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72)]],
  });
  readonly pending = signal(false);
  readonly showPassword = signal(false);
  readonly error = signal('');
  invalid(field: 'email' | 'password' | 'fullName'): boolean {
    const control = this.form.controls[field];
    return control.invalid && control.touched;
  }
  submit(): void {
    if (this.pending()) return;
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    this.error.set('');
    this.pending.set(true);
    const request = this.form.getRawValue();
    request.fullName = request.fullName.trim();
    this.auth
      .register(request)
      .pipe(
        finalize(() => this.pending.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: () => {
          void this.router.navigate(['/connexion'], {
            queryParams: { inscription: 'ok', email: request.email, retour: this.returnUrl },
          });
        },
        error: (error) =>
          this.error.set(
            error instanceof ApiError && error.status === 409
              ? 'Un compte existe déjà pour cette adresse e-mail. Vous pouvez vous connecter.'
              : errorMessage(error),
          ),
      });
  }
}

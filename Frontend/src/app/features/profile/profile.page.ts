import { Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize, forkJoin } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { HlmButton } from '@ui/button';
import { HlmInput } from '@ui/input';
import { HlmLabel } from '@ui/label';
import { AuthService } from '../../core/auth/auth.service';
import { ProfileResponse, UserResponse } from '../../core/auth/auth.models';
import { errorMessage } from '../../core/http/api-error';
import { AppDatePipe } from '../../shared/format.pipes';
import { PageHeader } from '../../shared/page-header';
import { ErrorState } from '../../shared/error-state';
import { LoadingState } from '../../shared/loading-state';
import { StatusBadge } from '../../shared/status-badge';
import { AppIcon } from '../../shared/icon';
import { ToastService } from '../../shared/toast.service';
import { UserApi } from './data/user.api';
@Component({
  selector: 'app-profile-page',
  imports: [
    ReactiveFormsModule,
    HlmButton,
    HlmInput,
    HlmLabel,
    AppDatePipe,
    PageHeader,
    ErrorState,
    LoadingState,
    StatusBadge,
    AppIcon,
  ],
  templateUrl: './profile.page.html',
})
export class ProfilePage implements OnInit {
  private readonly api = inject(UserApi);
  private readonly destroyRef = inject(DestroyRef);
  private readonly toasts = inject(ToastService);
  readonly auth = inject(AuthService);
  readonly loading = signal(true);
  readonly saving = signal(false);
  readonly error = signal('');
  readonly saveError = signal('');
  readonly user = signal<UserResponse | null>(null);
  readonly profile = signal<ProfileResponse | null>(null);
  readonly form = inject(FormBuilder).nonNullable.group({
    phone: ['', [Validators.pattern(/^(?:(?=.*[0-9])[+0-9 ]{6,20})?$/)]],
    company: ['', Validators.maxLength(150)],
    region: ['', Validators.maxLength(100)],
    bio: ['', Validators.maxLength(500)],
  });
  ngOnInit(): void {
    this.load();
  }
  load(): void {
    this.loading.set(true);
    this.error.set('');
    forkJoin({ user: this.api.me(), profile: this.api.profile() })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (result) => {
          this.user.set(result.user);
          this.profile.set(result.profile);
          this.form.reset({
            phone: result.profile.phone ?? '',
            company: result.profile.company ?? '',
            region: result.profile.region ?? '',
            bio: result.profile.bio ?? '',
          });
          this.loading.set(false);
        },
        error: (error) => {
          this.error.set(errorMessage(error));
          this.loading.set(false);
        },
      });
  }
  invalid(field: 'phone' | 'company' | 'region' | 'bio'): boolean {
    const control = this.form.controls[field];
    return control.invalid && control.touched;
  }
  save(): void {
    if (this.saving()) return;
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    this.saving.set(true);
    this.saveError.set('');
    const value = this.form.getRawValue();
    const request = {
      phone: value.phone || null,
      company: value.company || null,
      region: value.region || null,
      bio: value.bio || null,
    };
    this.api
      .saveProfile(request)
      .pipe(
        finalize(() => this.saving.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (profile) => {
          this.profile.set(profile);
          this.form.markAsPristine();
          this.toasts.show('Votre profil a été enregistré.');
        },
        error: (error) => this.saveError.set(errorMessage(error)),
      });
  }
}

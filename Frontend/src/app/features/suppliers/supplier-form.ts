import { Component, DestroyRef, inject, input, output, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize } from 'rxjs';
import { HlmButton } from '@ui/button';
import { HlmInput } from '@ui/input';
import { HlmLabel } from '@ui/label';
import { errorMessage } from '../../core/http/api-error';
import { AppIcon } from '../../shared/icon';
import { SuppliersApi } from './data/suppliers.api';
import { SupplierResponse } from './data/suppliers.types';

/** Ajout d'un fournisseur. La saisie est conservée si l'API refuse. */
@Component({
  selector: 'app-supplier-form',
  imports: [ReactiveFormsModule, HlmButton, HlmInput, HlmLabel, AppIcon],
  templateUrl: './supplier-form.html',
})
export class SupplierForm {
  private readonly api = inject(SuppliersApi);
  private readonly destroyRef = inject(DestroyRef);
  readonly projectId = input.required<number>();
  readonly categories = input<string[]>([]);
  readonly saved = output<SupplierResponse>();
  readonly cancelled = output<void>();
  readonly pending = signal(false);
  readonly error = signal('');

  readonly form = inject(FormBuilder).nonNullable.group({
    name: ['', [Validators.required, Validators.maxLength(255), Validators.pattern(/\S/)]],
    category: ['', Validators.maxLength(255)],
    contactEmail: ['', [Validators.email, Validators.maxLength(255)]],
    phone: ['', Validators.maxLength(50)],
    notes: ['', Validators.maxLength(16000)],
  });

  invalid(field: 'name' | 'contactEmail'): boolean {
    const control = this.form.controls[field];
    return control.invalid && control.touched;
  }

  submit(): void {
    if (this.pending()) return;
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    const value = this.form.getRawValue();
    this.pending.set(true);
    this.error.set('');
    this.api
      .createSupplier({
        projectId: this.projectId(),
        name: value.name.trim(),
        category: value.category.trim() || undefined,
        contactEmail: value.contactEmail.trim() || undefined,
        phone: value.phone.trim() || undefined,
        notes: value.notes.trim() || undefined,
      })
      .pipe(
        finalize(() => this.pending.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (supplier) => this.saved.emit(supplier),
        error: (error) => this.error.set(errorMessage(error)),
      });
  }
}

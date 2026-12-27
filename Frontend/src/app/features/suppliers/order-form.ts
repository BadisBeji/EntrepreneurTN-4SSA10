import { Component, DestroyRef, computed, inject, input, output, signal } from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { finalize } from 'rxjs';
import { HlmButton } from '@ui/button';
import { HlmInput } from '@ui/input';
import { HlmLabel } from '@ui/label';
import { errorMessage } from '../../core/http/api-error';
import { MoneyPipe } from '../../shared/format.pipes';
import { AppIcon } from '../../shared/icon';
import { SuppliersApi } from './data/suppliers.api';
import { OrderResponse, SupplierResponse } from './data/suppliers.types';

const MAX_LINES = 100;

/** Date du jour au format AAAA-MM-JJ, dans le fuseau de l'utilisateur. */
function today(): string {
  const now = new Date();
  const pad = (value: number) => String(value).padStart(2, '0');
  return `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`;
}

/** Création d'une commande : le total affiché est indicatif, le serveur le recalcule. */
@Component({
  selector: 'app-order-form',
  imports: [ReactiveFormsModule, HlmButton, HlmInput, HlmLabel, AppIcon, MoneyPipe],
  templateUrl: './order-form.html',
  styles: `
    .order-line {
      display: grid;
      grid-template-columns: minmax(0, 1fr) 110px 150px 44px;
      gap: 12px;
      align-items: start;
    }
    .remove-line {
      margin-top: 40px;
    }
    .order-total {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: 12px;
    }
    @media (max-width: 800px) {
      .order-line {
        grid-template-columns: 1fr 1fr 44px;
        padding-bottom: 16px;
        border-bottom: 1px solid var(--border);
      }
      .order-line .line-description {
        grid-column: 1 / -1;
      }
    }
  `,
})
export class OrderForm {
  private readonly api = inject(SuppliersApi);
  private readonly fb = inject(FormBuilder).nonNullable;
  private readonly destroyRef = inject(DestroyRef);
  readonly projectId = input.required<number>();
  readonly suppliers = input.required<SupplierResponse[]>();
  readonly saved = output<OrderResponse>();
  readonly cancelled = output<void>();
  readonly pending = signal(false);
  readonly error = signal('');
  readonly maxLines = MAX_LINES;

  readonly form = this.fb.group({
    supplierId: ['', Validators.required],
    orderDate: [today(), Validators.required],
    lines: this.fb.array([this.newLine()]),
  });
  private readonly values = toSignal(this.form.valueChanges, { initialValue: this.form.value });
  /** Calcul en millimes entiers : pas d'erreur d'arrondi à l'affichage. */
  readonly total = computed(() => {
    const millimes = (this.values().lines ?? []).reduce(
      (sum, line) => sum + Math.round((line.unitPrice ?? 0) * 1000) * (line.quantity ?? 0),
      0,
    );
    return millimes / 1000;
  });

  get lines() {
    return this.form.controls.lines;
  }

  addLine(): void {
    if (this.lines.length < MAX_LINES) this.lines.push(this.newLine());
  }

  removeLine(index: number): void {
    if (this.lines.length > 1) this.lines.removeAt(index);
  }

  invalidLine(index: number, field: 'description' | 'quantity' | 'unitPrice'): boolean {
    const control = this.lines.at(index).controls[field];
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
      .createOrder({
        projectId: this.projectId(),
        supplierId: value.supplierId,
        orderDate: value.orderDate,
        lines: value.lines.map((line) => ({
          description: line.description.trim(),
          quantity: line.quantity ?? 0,
          unitPrice: line.unitPrice ?? 0,
        })),
      })
      .pipe(
        finalize(() => this.pending.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (order) => this.saved.emit(order),
        error: (error) => this.error.set(errorMessage(error)),
      });
  }

  private newLine() {
    return this.fb.group({
      description: ['', [Validators.required, Validators.maxLength(500), Validators.pattern(/\S/)]],
      quantity: [
        1 as number | null,
        [
          Validators.required,
          Validators.min(1),
          Validators.max(2147483647),
          Validators.pattern(/^\d+$/),
        ],
      ],
      unitPrice: [
        null as number | null,
        [
          Validators.required,
          Validators.min(0.001),
          Validators.max(999999999.999),
          Validators.pattern(/^\d+(\.\d{1,3})?$/),
        ],
      ],
    });
  }
}

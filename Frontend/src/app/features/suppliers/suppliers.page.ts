import {
  Component,
  DestroyRef,
  ElementRef,
  OnInit,
  computed,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute } from '@angular/router';
import { finalize, forkJoin } from 'rxjs';
import { HlmButton } from '@ui/button';
import { errorMessage } from '../../core/http/api-error';
import { EmptyState } from '../../shared/empty-state';
import { ErrorState } from '../../shared/error-state';
import { AppDatePipe, MoneyPipe } from '../../shared/format.pipes';
import { AppIcon } from '../../shared/icon';
import { LoadingState } from '../../shared/loading-state';
import { StatusBadge } from '../../shared/status-badge';
import { ToastService } from '../../shared/toast.service';
import { SuppliersApi } from './data/suppliers.api';
import { OrderResponse, OrderStatus, SupplierResponse } from './data/suppliers.types';
import { OrderForm } from './order-form';
import { SupplierForm } from './supplier-form';

type View = 'suppliers' | 'orders';

const STATUS_LABELS: Record<OrderStatus, string> = {
  DRAFT: 'Brouillon',
  CONFIRMED: 'Confirmée',
  DELIVERED: 'Livrée',
  CANCELLED: 'Annulée',
};
/** Mêmes transitions que le serveur, qui reste l'arbitre (409). */
const NEXT_STATUSES: Record<OrderStatus, OrderStatus[]> = {
  DRAFT: ['CONFIRMED', 'CANCELLED'],
  CONFIRMED: ['DELIVERED', 'CANCELLED'],
  DELIVERED: [],
  CANCELLED: [],
};
const ACTION_LABELS: Record<OrderStatus, string> = {
  DRAFT: '',
  CONFIRMED: 'Confirmer',
  DELIVERED: 'Marquer livrée',
  CANCELLED: 'Annuler la commande',
};

/** Onglet « Fournisseurs » d'un projet : carnet de fournisseurs et commandes d'achat. */
@Component({
  selector: 'app-suppliers-page',
  imports: [
    HlmButton,
    AppIcon,
    EmptyState,
    ErrorState,
    LoadingState,
    StatusBadge,
    AppDatePipe,
    MoneyPipe,
    SupplierForm,
    OrderForm,
  ],
  templateUrl: './suppliers.page.html',
  styles: `
    .suppliers-toolbar {
      flex-wrap: wrap;
    }
    .order-number {
      white-space: nowrap;
    }
    .toolbar-actions {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 12px;
    }
    .category-filter {
      width: auto;
    }
    .row-button {
      padding: 0;
      border: 0;
      background: none;
      font-family: inherit;
      text-align: left;
      cursor: pointer;
    }
    .detail-list {
      display: grid;
      grid-template-columns: auto minmax(0, 1fr);
      gap: 10px 20px;
      margin-top: 16px;
      font-size: 13px;
    }
    .detail-list dt {
      color: var(--muted);
    }
    .detail-list dd {
      margin: 0;
      overflow-wrap: anywhere;
      white-space: pre-line;
    }
    .detail-lines {
      width: 100%;
      margin-top: 18px;
      border-collapse: collapse;
      font-size: 13px;
      text-align: left;
    }
    .detail-lines th,
    .detail-lines td {
      padding: 8px 8px 8px 0;
      border-bottom: 1px solid var(--border);
      overflow-wrap: anywhere;
    }
    .detail-lines .number {
      text-align: right;
      white-space: nowrap;
    }
    .detail-dialog {
      width: min(620px, calc(100vw - 32px));
    }
  `,
})
export class SuppliersPage implements OnInit {
  private readonly api = inject(SuppliersApi);
  private readonly toasts = inject(ToastService);
  private readonly destroyRef = inject(DestroyRef);
  readonly projectId = Number(inject(ActivatedRoute).parent?.snapshot.paramMap.get('projectId'));
  readonly suppliers = signal<SupplierResponse[]>([]);
  readonly orders = signal<OrderResponse[]>([]);
  readonly loading = signal(true);
  readonly error = signal('');
  readonly view = signal<View>('suppliers');
  readonly formOpen = signal(false);
  readonly category = signal('');
  readonly selectedSupplier = signal<SupplierResponse | null>(null);
  readonly selectedOrder = signal<OrderResponse | null>(null);
  readonly change = signal<{ order: OrderResponse; status: OrderStatus } | null>(null);
  readonly changing = signal(false);
  readonly changeError = signal('');
  readonly statusLabels = STATUS_LABELS;
  readonly nextStatuses = NEXT_STATUSES;
  readonly actionLabels = ACTION_LABELS;
  private readonly detailDialog = viewChild<ElementRef<HTMLDialogElement>>('detailDialog');
  private readonly changeDialog = viewChild<ElementRef<HTMLDialogElement>>('changeDialog');

  readonly categories = computed(() => {
    const byKey = new Map<string, string>();
    for (const { category } of this.suppliers()) {
      if (category && !byKey.has(category.toLowerCase())) {
        byKey.set(category.toLowerCase(), category);
      }
    }
    return [...byKey.values()].sort((a, b) => a.localeCompare(b, 'fr'));
  });
  readonly filtered = computed(() => {
    const wanted = this.category().toLowerCase();
    return this.suppliers().filter((item) => !wanted || item.category?.toLowerCase() === wanted);
  });
  private readonly supplierNames = computed(
    () => new Map(this.suppliers().map((item) => [item.id, item.name])),
  );

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.error.set('');
    forkJoin({
      suppliers: this.api.listSuppliers(this.projectId),
      orders: this.api.listOrders(this.projectId),
    })
      .pipe(
        finalize(() => this.loading.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: ({ suppliers, orders }) => {
          this.suppliers.set(suppliers);
          this.orders.set(orders);
        },
        error: (error) => this.error.set(errorMessage(error)),
      });
  }

  show(view: View): void {
    this.view.set(view);
    this.formOpen.set(false);
  }

  onCategory(event: Event): void {
    this.category.set((event.target as HTMLSelectElement).value);
  }

  supplierName(id: string): string {
    return this.supplierNames().get(id) ?? 'Fournisseur inconnu';
  }

  tone(status: OrderStatus): 'neutral' | 'success' | 'warning' {
    if (status === 'DRAFT') return 'warning';
    return status === 'CANCELLED' ? 'neutral' : 'success';
  }

  onSupplierSaved(supplier: SupplierResponse): void {
    this.suppliers.update((items) =>
      [...items, supplier].sort((a, b) => a.name.localeCompare(b.name, 'fr')),
    );
    this.category.set('');
    this.formOpen.set(false);
    this.toasts.show(`Le fournisseur « ${supplier.name} » a été ajouté.`);
  }

  onOrderSaved(order: OrderResponse): void {
    this.orders.update((items) => [order, ...items]);
    this.formOpen.set(false);
    this.toasts.show(`La commande ${order.orderNumber} a été créée.`);
  }

  openSupplier(supplier: SupplierResponse): void {
    this.selectedOrder.set(null);
    this.selectedSupplier.set(supplier);
    this.detailDialog()?.nativeElement.showModal();
  }

  openOrder(order: OrderResponse): void {
    this.selectedSupplier.set(null);
    this.selectedOrder.set(order);
    this.detailDialog()?.nativeElement.showModal();
  }

  closeDetail(): void {
    this.detailDialog()?.nativeElement.close();
  }

  askChange(order: OrderResponse, status: OrderStatus): void {
    this.changeError.set('');
    this.change.set({ order, status });
    this.changeDialog()?.nativeElement.showModal();
  }

  closeChange(): void {
    if (!this.changing()) this.changeDialog()?.nativeElement.close();
  }

  applyChange(): void {
    const change = this.change();
    if (!change || this.changing()) return;
    this.changing.set(true);
    this.changeError.set('');
    this.api
      .updateOrderStatus(change.order.id, { status: change.status })
      .pipe(
        finalize(() => this.changing.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (updated) => {
          this.orders.update((items) =>
            items.map((item) => (item.id === updated.id ? updated : item)),
          );
          this.changeDialog()?.nativeElement.close();
          this.toasts.show(
            `Commande ${updated.orderNumber} : ${STATUS_LABELS[updated.status].toLowerCase()}.`,
          );
        },
        error: (error) => this.changeError.set(errorMessage(error)),
      });
  }
}

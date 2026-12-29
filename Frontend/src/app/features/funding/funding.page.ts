import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { finalize, forkJoin } from 'rxjs';
import { HlmButton } from '@ui/button';
import { HlmInput } from '@ui/input';
import { HlmLabel } from '@ui/label';
import { errorMessage, toApiError } from '../../core/http/api-error';
import { EmptyState } from '../../shared/empty-state';
import { ErrorState } from '../../shared/error-state';
import { LoadingState } from '../../shared/loading-state';
import { MoneyPipe, AppDatePipe } from '../../shared/format.pipes';
import { StatusBadge } from '../../shared/status-badge';
import { ToastService } from '../../shared/toast.service';
import { FundingApi } from './data/funding.api';
import {
  ApplicationResponse,
  ApplicationStatusUpdate,
  EligibilityResponse,
  ProgramResponse,
} from './data/funding.types';

type Status = ApplicationStatusUpdate['status'];
const LABELS: Record<Status, string> = {
  DRAFT: 'Brouillon',
  SUBMITTED: 'Soumise',
  ACCEPTED: 'Acceptée',
  REJECTED: 'Refusée',
  WITHDRAWN: 'Retirée',
};
const NEXT: Record<Status, Status[]> = {
  DRAFT: ['SUBMITTED', 'WITHDRAWN'],
  SUBMITTED: ['ACCEPTED', 'REJECTED', 'WITHDRAWN'],
  ACCEPTED: [],
  REJECTED: [],
  WITHDRAWN: [],
};
const ACTION: Record<Status, string> = {
  DRAFT: '',
  SUBMITTED: 'Soumettre',
  ACCEPTED: 'Marquer acceptée',
  REJECTED: 'Marquer refusée',
  WITHDRAWN: 'Retirer',
};

@Component({
  selector: 'app-funding-page',
  imports: [
    ReactiveFormsModule,
    HlmButton,
    HlmInput,
    HlmLabel,
    EmptyState,
    ErrorState,
    LoadingState,
    MoneyPipe,
    AppDatePipe,
    StatusBadge,
  ],
  templateUrl: './funding.page.html',
  styleUrl: './funding.page.css',
})
export class FundingPage {
  private readonly api = inject(FundingApi);
  private readonly destroyRef = inject(DestroyRef);
  private readonly toasts = inject(ToastService);
  private readonly fb = inject(FormBuilder);
  private readonly route = inject(ActivatedRoute);
  readonly projectId = signal(0);
  readonly programs = signal<EligibilityResponse[]>([]);
  readonly applications = signal<ApplicationResponse[]>([]);
  readonly loading = signal(true);
  readonly error = signal('');
  readonly actionError = signal('');
  readonly fieldError = signal('');
  readonly busy = signal(false);
  readonly selected = signal<ProgramResponse | null>(null);
  readonly change = signal<{ application: ApplicationResponse; status: Status } | null>(null);
  readonly filter = signal('');
  readonly labels = LABELS;
  readonly actions = ACTION;
  readonly next = NEXT;
  readonly statuses: Status[] = ['DRAFT', 'SUBMITTED', 'ACCEPTED', 'REJECTED', 'WITHDRAWN'];
  readonly filtered = computed(() =>
    this.applications().filter((a) => !this.filter() || a.status === this.filter()),
  );
  readonly form = this.fb.nonNullable.group({
    amount: [0, [Validators.required, Validators.min(0.001)]],
    notes: ['', Validators.maxLength(1000)],
  });
  readonly decision = this.fb.nonNullable.group({ amount: [0, Validators.min(0.001)] });

  constructor() {
    const projectRoute = this.route.pathFromRoot.find((route) => route.snapshot.paramMap.has('projectId'));
    projectRoute?.paramMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((params) => {
      this.projectId.set(Number(params.get('projectId')));
      this.selected.set(null);
      this.change.set(null);
      this.load();
    });
  }
  load(): void {
    if (!Number.isSafeInteger(this.projectId()) || this.projectId() < 1) {
      this.error.set('Ce projet est introuvable.');
      this.loading.set(false);
      return;
    }
    this.loading.set(true);
    this.error.set('');
    forkJoin({
      programs: this.api.getEligibility(this.projectId()),
      applications: this.api.listApplications(this.projectId()),
    })
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (result) => {
          this.programs.set(result.programs);
          this.applications.set(result.applications);
          this.loading.set(false);
        },
        error: (error) => {
          this.error.set(
            toApiError(error).status === 503
              ? 'La feuille de route est indisponible. Réessayez dans un instant.'
              : errorMessage(error),
          );
          this.loading.set(false);
        },
      });
  }
  select(program: ProgramResponse): void {
    this.selected.set(program);
    this.form.reset({ amount: program.minAmount || 0, notes: '' });
    this.fieldError.set('');
    this.actionError.set('');
  }
  cancel(): void {
    if (this.busy()) return;
    this.selected.set(null);
    this.change.set(null);
    this.actionError.set('');
    this.fieldError.set('');
  }
  create(): void {
    const program = this.selected();
    if (!program?.id || this.busy()) return;
    this.form.markAllAsTouched();
    const { amount, notes } = this.form.getRawValue();
    if (
      this.form.invalid ||
      !Number.isFinite(amount) ||
      (program.minAmount != null && amount < program.minAmount) ||
      (program.maxAmount != null && amount > program.maxAmount) ||
      !/^\d+(\.\d{1,3})?$/.test(String(amount))
    ) {
      this.fieldError.set(
        'Saisissez un montant positif, avec au plus trois décimales, dans les limites du programme.',
      );
      return;
    }
    this.busy.set(true);
    this.fieldError.set('');
    this.actionError.set('');
    this.api
      .createApplication({
        projectId: this.projectId(),
        programId: program.id,
        requestedAmount: amount,
        notes: notes.trim() || undefined,
      })
      .pipe(
        finalize(() => this.busy.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: () => {
          this.selected.set(null);
          this.toasts.show('La candidature a été créée.');
          this.load();
        },
        error: (error) => {
          const status = toApiError(error).status;
          if (status === 400) this.fieldError.set(errorMessage(error));
          else this.actionError.set(errorMessage(error));
          if (status === 409) this.refreshPrograms();
        },
      });
  }
  ask(application: ApplicationResponse, status: Status): void {
    this.change.set({ application, status });
    this.decision.reset({ amount: application.requestedAmount ?? 0 });
    this.actionError.set('');
    this.fieldError.set('');
  }
  apply(): void {
    const change = this.change();
    if (!change?.application.id || this.busy()) return;
    const amount = this.decision.controls.amount.value;
    if (
      change.status === 'ACCEPTED' &&
      (!Number.isFinite(amount) ||
        amount <= 0 ||
        amount > (change.application.requestedAmount ?? 0) ||
        !/^\d+(\.\d{1,3})?$/.test(String(amount)))
    ) {
      this.fieldError.set(
        'Le montant doit être positif et ne pas dépasser le montant demandé (trois décimales maximum).',
      );
      return;
    }
    this.busy.set(true);
    this.actionError.set('');
    this.fieldError.set('');
    this.api
      .updateApplicationStatus(change.application.id, {
        status: change.status,
        grantedAmount: change.status === 'ACCEPTED' ? amount : undefined,
      })
      .pipe(
        finalize(() => this.busy.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: () => {
          this.change.set(null);
          this.toasts.show('Le statut de la candidature a été mis à jour.');
          this.load();
        },
        error: (error) => {
          const status = toApiError(error).status;
          if (status === 400) this.fieldError.set(errorMessage(error));
          else this.actionError.set(errorMessage(error));
          if (status === 409) {
            this.change.set(null);
            this.load();
          }
        },
      });
  }
  private refreshPrograms(): void {
    this.api
      .getEligibility(this.projectId())
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (programs) => this.programs.set(programs),
        error: () => {
          /* The next retry can refresh the catalogue. */
        },
      });
  }
  setFilter(event: Event): void {
    this.filter.set((event.target as HTMLSelectElement).value);
  }
  tone(status: Status): 'neutral' | 'success' | 'warning' {
    return status === 'ACCEPTED'
      ? 'success'
      : status === 'SUBMITTED' || status === 'DRAFT'
        ? 'warning'
        : 'neutral';
  }
  safeUrl(url?: string | null): string | null {
    if (!url) return null;
    try {
      const parsed = new URL(url);
      return parsed.protocol === 'https:' || parsed.protocol === 'http:' ? parsed.href : null;
    } catch {
      return null;
    }
  }
}

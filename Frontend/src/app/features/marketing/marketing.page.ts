import {
  Component,
  DestroyRef,
  ElementRef,
  computed,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import {
  AbstractControl,
  FormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  ValidatorFn,
  Validators,
} from '@angular/forms';
import { finalize } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { HlmButton } from '@ui/button';
import { HlmInput } from '@ui/input';
import { HlmLabel } from '@ui/label';
import { PageHeader } from '../../shared/page-header';
import { LoadingState } from '../../shared/loading-state';
import { ErrorState } from '../../shared/error-state';
import { EmptyState } from '../../shared/empty-state';
import { StatusBadge } from '../../shared/status-badge';
import { AppIcon } from '../../shared/icon';
import { AppDatePipe, MoneyPipe } from '../../shared/format.pipes';
import { ToastService } from '../../shared/toast.service';
import { toApiError } from '../../core/http/api-error';
import { MarketingApi } from './data/marketing.api';
import type {
  CampaignRequest,
  CampaignResponse,
  CompetitorResponse,
  WatchEntryResponse,
} from './data/marketing.types';

type SectionTab = 'competitors' | 'campaigns';
type CampaignStatus = 'DRAFT' | 'ACTIVE' | 'DONE';
type CampaignFilter = 'ALL' | CampaignStatus;
type CampaignChannel = CampaignRequest['channel'];

const dateRangeValidator: ValidatorFn = (group: AbstractControl): ValidationErrors | null => {
  const start = group.get('startDate')?.value as string | null;
  const end = group.get('endDate')?.value as string | null;
  if (start && end && end < start) {
    return { dateRange: true };
  }
  return null;
};

const optionalHttpUrlValidator: ValidatorFn = (
  control: AbstractControl,
): ValidationErrors | null => {
  const value = String(control.value ?? '').trim();
  if (!value) return null;
  return /^https?:\/\/\S+$/i.test(value) ? null : { httpUrl: true };
};

const optionalBudgetValidator: ValidatorFn = (
  control: AbstractControl,
): ValidationErrors | null => {
  const value = String(control.value ?? '').trim();
  if (!value) return null;
  const normalized = value.replace(',', '.');
  if (!/^\d{1,9}(\.\d{1,3})?$/.test(normalized)) {
    return { budget: true };
  }
  const parsed = Number(normalized);
  return Number.isFinite(parsed) && parsed >= 0 ? null : { budget: true };
};

@Component({
  selector: 'app-marketing-page',
  imports: [
    ReactiveFormsModule,
    HlmButton,
    HlmInput,
    HlmLabel,
    PageHeader,
    LoadingState,
    ErrorState,
    EmptyState,
    StatusBadge,
    AppIcon,
    AppDatePipe,
    MoneyPipe,
  ],
  templateUrl: './marketing.page.html',
  styleUrl: './marketing.page.css',
})
export class MarketingPage {
  private readonly api = inject(MarketingApi);
  private readonly route = inject(ActivatedRoute);
  private readonly fb = inject(FormBuilder);
  private readonly toasts = inject(ToastService);
  private readonly destroyRef = inject(DestroyRef);

  private readonly launchDialog = viewChild<ElementRef<HTMLDialogElement>>('launchDialog');

  readonly activeTab = signal<SectionTab>('competitors');
  readonly projectId = signal<number | null>(null);

  // Competitors state
  readonly competitors = signal<CompetitorResponse[]>([]);
  readonly competitorsLoading = signal(true);
  readonly competitorsError = signal('');
  readonly competitorSubmitting = signal(false);
  readonly competitorFormError = signal('');
  readonly showCompetitorForm = signal(false);

  // Watch entries state (per selected competitor)
  readonly selectedCompetitorId = signal<number | null>(null);
  readonly watchEntries = signal<WatchEntryResponse[]>([]);
  readonly watchLoading = signal(false);
  readonly watchError = signal('');
  readonly watchSubmitting = signal(false);
  readonly watchFormError = signal('');

  // Campaigns state
  readonly campaigns = signal<CampaignResponse[]>([]);
  readonly campaignsLoading = signal(true);
  readonly campaignsError = signal('');
  readonly campaignFilter = signal<CampaignFilter>('ALL');
  readonly campaignSubmitting = signal(false);
  readonly campaignFormError = signal('');
  readonly showCampaignForm = signal(false);
  readonly statusPendingId = signal<number | null>(null);
  readonly statusError = signal('');
  readonly asyncNotice = signal('');
  readonly campaignToLaunch = signal<CampaignResponse | null>(null);

  readonly selectedCompetitor = computed(() => {
    const id = this.selectedCompetitorId();
    return this.competitors().find((c) => c.id === id) ?? null;
  });

  readonly channelOptions: ReadonlyArray<{ value: CampaignChannel; label: string }> = [
    { value: 'SOCIAL', label: 'Réseaux sociaux' },
    { value: 'EMAIL', label: 'E-mail' },
    { value: 'EVENT', label: 'Événement' },
    { value: 'OTHER', label: 'Autre' },
  ];

  readonly statusFilters: ReadonlyArray<{ value: CampaignFilter; label: string }> = [
    { value: 'ALL', label: 'Toutes' },
    { value: 'DRAFT', label: 'Brouillons' },
    { value: 'ACTIVE', label: 'Actives' },
    { value: 'DONE', label: 'Terminées' },
  ];

  readonly competitorForm = this.fb.nonNullable.group({
    name: ['', [Validators.required, Validators.maxLength(255)]],
    website: ['', [Validators.maxLength(2048), optionalHttpUrlValidator]],
    notes: ['', [Validators.maxLength(16000)]],
  });

  readonly watchForm = this.fb.nonNullable.group({
    title: ['', [Validators.required, Validators.maxLength(255)]],
    observedAt: [''],
    sourceUrl: ['', [Validators.maxLength(2048), optionalHttpUrlValidator]],
    summary: ['', [Validators.maxLength(16000)]],
  });

  readonly campaignForm = this.fb.nonNullable.group(
    {
      channel: ['SOCIAL' as CampaignChannel, [Validators.required]],
      objective: ['', [Validators.required, Validators.maxLength(16000)]],
      budget: ['', [optionalBudgetValidator]],
      startDate: [''],
      endDate: [''],
    },
    { validators: dateRangeValidator },
  );

  constructor() {
    this.route.parent?.paramMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((params) => {
      const raw = params.get('projectId') ?? this.findProjectId();
      const id = Number(raw);
      if (!Number.isSafeInteger(id) || id < 1) {
        this.projectId.set(null);
        this.competitorsError.set('Projet introuvable.');
        this.campaignsError.set('Projet introuvable.');
        this.competitorsLoading.set(false);
        this.campaignsLoading.set(false);
        return;
      }
      this.projectId.set(id);
      this.selectedCompetitorId.set(null);
      this.watchEntries.set([]);
      this.loadCompetitors();
      this.loadCampaigns();
    });
  }

  private findProjectId(): string | null {
    for (const snapshot of [...this.route.snapshot.pathFromRoot].reverse()) {
      const id = snapshot.paramMap.get('projectId');
      if (id) return id;
    }
    return null;
  }

  setTab(tab: SectionTab): void {
    this.activeTab.set(tab);
  }

  // --- Competitors ---

  loadCompetitors(): void {
    const id = this.projectId();
    if (!id) return;
    this.competitorsLoading.set(true);
    this.competitorsError.set('');
    this.api
      .listCompetitors(id)
      .pipe(
        finalize(() => this.competitorsLoading.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (items) => {
          this.competitors.set(items);
          const current = this.selectedCompetitorId();
          if (current && items.some((c) => c.id === current)) {
            this.loadWatchEntries(current);
          } else if (items.length > 0 && items[0].id != null) {
            this.selectCompetitor(items[0].id);
          } else {
            this.selectedCompetitorId.set(null);
            this.watchEntries.set([]);
          }
        },
        error: (err) => this.competitorsError.set(this.formatError(err)),
      });
  }

  toggleCompetitorForm(): void {
    this.competitorFormError.set('');
    this.showCompetitorForm.update((open) => !open);
  }

  submitCompetitor(): void {
    const projectId = this.projectId();
    if (!projectId || this.competitorSubmitting()) return;
    if (this.competitorForm.invalid) {
      this.competitorForm.markAllAsTouched();
      return;
    }
    const raw = this.competitorForm.getRawValue();
    const name = raw.name.trim();
    if (!name) {
      this.competitorForm.controls.name.setErrors({ required: true });
      return;
    }
    this.competitorSubmitting.set(true);
    this.competitorFormError.set('');
    this.api
      .createCompetitor({
        projectId,
        name,
        website: raw.website.trim() || undefined,
        notes: raw.notes.trim() || undefined,
      })
      .pipe(
        finalize(() => this.competitorSubmitting.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (created) => {
          this.competitors.update((list) => [...list, created]);
          this.competitorForm.reset();
          this.showCompetitorForm.set(false);
          this.toasts.show(`Concurrent « ${created.name ?? name} » ajouté.`);
          if (created.id != null) {
            this.selectCompetitor(created.id);
          }
        },
        error: (err) => this.competitorFormError.set(this.formatError(err)),
      });
  }

  selectCompetitor(competitorId: number): void {
    this.selectedCompetitorId.set(competitorId);
    this.watchFormError.set('');
    this.watchForm.reset();
    this.loadWatchEntries(competitorId);
  }

  // --- Watch entries ---

  loadWatchEntries(competitorId: number): void {
    this.watchLoading.set(true);
    this.watchError.set('');
    this.api
      .listWatchEntries(competitorId)
      .pipe(
        finalize(() => this.watchLoading.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (entries) => this.watchEntries.set(this.sortWatchEntriesNewestFirst(entries)),
        error: (err) => this.watchError.set(this.formatError(err)),
      });
  }

  submitWatchEntry(): void {
    const competitorId = this.selectedCompetitorId();
    if (!competitorId || this.watchSubmitting()) return;
    if (this.watchForm.invalid) {
      this.watchForm.markAllAsTouched();
      return;
    }
    const raw = this.watchForm.getRawValue();
    const title = raw.title.trim();
    if (!title) {
      this.watchForm.controls.title.setErrors({ required: true });
      return;
    }
    this.watchSubmitting.set(true);
    this.watchFormError.set('');
    this.api
      .addWatchEntry(competitorId, {
        title,
        observedAt: raw.observedAt || undefined,
        sourceUrl: raw.sourceUrl.trim() || undefined,
        summary: raw.summary.trim() || undefined,
      })
      .pipe(
        finalize(() => this.watchSubmitting.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (entry) => {
          this.watchEntries.update((list) => this.sortWatchEntriesNewestFirst([...list, entry]));
          this.watchForm.reset();
          this.toasts.show('Observation ajoutée.');
        },
        error: (err) => this.watchFormError.set(this.formatError(err)),
      });
  }

  // --- Campaigns ---

  loadCampaigns(): void {
    const id = this.projectId();
    if (!id) return;
    this.campaignsLoading.set(true);
    this.campaignsError.set('');
    const filter = this.campaignFilter();
    this.api
      .listCampaigns(id, filter === 'ALL' ? undefined : { status: filter })
      .pipe(
        finalize(() => this.campaignsLoading.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (items) => this.campaigns.set(items),
        error: (err) => this.campaignsError.set(this.formatError(err)),
      });
  }

  setCampaignFilter(filter: CampaignFilter): void {
    if (this.campaignFilter() === filter) return;
    this.campaignFilter.set(filter);
    this.loadCampaigns();
  }

  toggleCampaignForm(): void {
    this.campaignFormError.set('');
    this.showCampaignForm.update((open) => !open);
  }

  submitCampaign(): void {
    const projectId = this.projectId();
    if (!projectId || this.campaignSubmitting()) return;
    if (this.campaignForm.invalid) {
      this.campaignForm.markAllAsTouched();
      return;
    }
    const raw = this.campaignForm.getRawValue();
    const objective = raw.objective.trim();
    if (!objective) {
      this.campaignForm.controls.objective.setErrors({ required: true });
      return;
    }
    let budget: number | undefined;
    const budgetText = String(raw.budget ?? '').trim();
    if (budgetText !== '') {
      const parsed = Number(budgetText.replace(',', '.'));
      if (!Number.isFinite(parsed) || parsed < 0) {
        this.campaignForm.controls.budget.setErrors({ budget: true });
        this.campaignForm.controls.budget.markAsTouched();
        return;
      }
      budget = parsed;
    }

    this.campaignSubmitting.set(true);
    this.campaignFormError.set('');
    this.api
      .createCampaign({
        projectId,
        channel: raw.channel,
        objective,
        budget,
        startDate: raw.startDate || undefined,
        endDate: raw.endDate || undefined,
      })
      .pipe(
        finalize(() => this.campaignSubmitting.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: () => {
          this.campaignForm.reset({
            channel: 'SOCIAL',
            objective: '',
            budget: '',
            startDate: '',
            endDate: '',
          });
          this.showCampaignForm.set(false);
          this.toasts.show('Campagne créée en brouillon.');
          this.loadCampaigns();
        },
        error: (err) => this.campaignFormError.set(this.formatError(err)),
      });
  }

  nextStatus(status?: CampaignStatus): CampaignStatus | null {
    if (status === 'DRAFT') return 'ACTIVE';
    if (status === 'ACTIVE') return 'DONE';
    return null;
  }

  askLaunch(campaign: CampaignResponse): void {
    this.statusError.set('');
    this.campaignToLaunch.set(campaign);
    this.launchDialog()?.nativeElement.showModal();
  }

  closeLaunchDialog(): void {
    if (this.statusPendingId() == null) {
      this.launchDialog()?.nativeElement.close();
      this.campaignToLaunch.set(null);
    }
  }

  confirmLaunch(): void {
    const campaign = this.campaignToLaunch();
    if (!campaign?.id) return;
    this.applyStatusChange(campaign.id, 'ACTIVE', true);
  }

  finishCampaign(campaign: CampaignResponse): void {
    if (!campaign.id) return;
    this.applyStatusChange(campaign.id, 'DONE', false);
  }

  private applyStatusChange(
    campaignId: number,
    next: CampaignStatus,
    fromDialog: boolean,
  ): void {
    if (this.statusPendingId() != null) return;
    this.statusPendingId.set(campaignId);
    this.statusError.set('');
    this.api
      .updateCampaignStatus(campaignId, { status: next })
      .pipe(
        finalize(() => this.statusPendingId.set(null)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (updated) => {
          if (fromDialog) {
            this.launchDialog()?.nativeElement.close();
            this.campaignToLaunch.set(null);
            this.asyncNotice.set(
              'Campagne lancée. La feuille de route va se mettre à jour automatiquement (un léger délai est possible).',
            );
            this.toasts.show('Campagne lancée.');
          } else {
            this.toasts.show('Campagne marquée comme terminée.');
          }
          const filter = this.campaignFilter();
          if (filter !== 'ALL' && updated.status !== filter) {
            this.campaigns.update((list) => list.filter((c) => c.id !== campaignId));
          } else {
            this.campaigns.update((list) =>
              list.map((c) => (c.id === campaignId ? updated : c)),
            );
          }
        },
        error: (err) => {
          const apiError = toApiError(err);
          this.statusError.set(this.formatError(err));
          if (apiError.status === 409) {
            this.loadCampaigns();
          }
          if (fromDialog) {
            this.launchDialog()?.nativeElement.close();
            this.campaignToLaunch.set(null);
          }
        },
      });
  }

  channelLabel(channel?: string): string {
    return this.channelOptions.find((o) => o.value === channel)?.label ?? channel ?? '—';
  }

  statusLabel(status?: CampaignStatus): string {
    switch (status) {
      case 'DRAFT':
        return 'Brouillon';
      case 'ACTIVE':
        return 'Active';
      case 'DONE':
        return 'Terminée';
      default:
        return '—';
    }
  }

  statusTone(status?: CampaignStatus): 'neutral' | 'success' | 'warning' {
    switch (status) {
      case 'ACTIVE':
        return 'success';
      case 'DRAFT':
        return 'warning';
      default:
        return 'neutral';
    }
  }

  private sortWatchEntriesNewestFirst(entries: WatchEntryResponse[]): WatchEntryResponse[] {
    return [...entries].sort((a, b) => {
      const dateA = a.observedAt ?? '';
      const dateB = b.observedAt ?? '';
      if (dateA !== dateB) return dateB.localeCompare(dateA);
      return (b.id ?? 0) - (a.id ?? 0);
    });
  }

  private formatError(err: unknown): string {
    const apiError = toApiError(err);
    if (apiError.status === 404) {
      return 'Projet ou ressource introuvable.';
    }
    if (apiError.status === 409) {
      return 'Cette transition de statut n’est pas autorisée.';
    }
    if (apiError.status === 503) {
      return 'Le service roadmap est temporairement indisponible. Réessayez dans quelques instants.';
    }
    return apiError.message;
  }
}

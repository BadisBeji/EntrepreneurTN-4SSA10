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
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';
import { finalize, forkJoin, switchMap } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { HlmButton } from '@ui/button';
import { HlmInput } from '@ui/input';
import { HlmLabel } from '@ui/label';
import { AppIcon } from '../../shared/icon';
import { ErrorState } from '../../shared/error-state';
import { LoadingState } from '../../shared/loading-state';
import { EmptyState } from '../../shared/empty-state';
import { StatusBadge } from '../../shared/status-badge';
import { AppDatePipe } from '../../shared/format.pipes';
import { ToastService } from '../../shared/toast.service';
import { AuthService } from '../../core/auth/auth.service';
import { ApiError, errorMessage, toApiError } from '../../core/http/api-error';
import { ProjectsApi } from '../projects/data/projects.api';
import { PROJECT_TYPES, Project, ProjectType } from '../projects/data/projects.models';
import { LegalApi } from './data/legal.api';
import type * as Types from './data/legal.types';

type TrackingStatus = NonNullable<Types.TrackingResponse['status']>;
type Tone = 'neutral' | 'success' | 'warning';
type AdminField = 'title' | 'authority' | 'estimatedDays';

interface ProcedureItem {
  procedure: Types.ProcedureResponse;
  tracking: Types.TrackingResponse | null;
}

interface PendingCompletion {
  procedureId: number;
  trackingId: number;
  title: string;
}

const STATUSES: TrackingStatus[] = ['NOT_STARTED', 'IN_PROGRESS', 'COMPLETED'];
const STATUS_LABELS: Record<TrackingStatus, string> = {
  NOT_STARTED: 'Non commencée',
  IN_PROGRESS: 'En cours',
  COMPLETED: 'Terminée',
};
const STATUS_TONES: Record<TrackingStatus, Tone> = {
  NOT_STARTED: 'neutral',
  IN_PROGRESS: 'warning',
  COMPLETED: 'success',
};

/** Onglet « Juridique » d'un projet : catalogue des démarches, documents requis et suivi. */
@Component({
  selector: 'app-legal-page',
  imports: [
    ReactiveFormsModule,
    HlmButton,
    HlmInput,
    HlmLabel,
    AppIcon,
    ErrorState,
    LoadingState,
    EmptyState,
    StatusBadge,
    AppDatePipe,
  ],
  templateUrl: './legal.page.html',
})
export class LegalPage implements OnInit {
  private readonly legal = inject(LegalApi);
  private readonly projects = inject(ProjectsApi);
  private readonly toasts = inject(ToastService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly auth = inject(AuthService);
  private readonly fb = inject(FormBuilder);

  readonly projectId = Number(inject(ActivatedRoute).parent?.snapshot.paramMap.get('projectId'));

  readonly loading = signal(true);
  readonly loadError = signal('');
  readonly project = signal<Project | null>(null);
  readonly procedures = signal<Types.ProcedureResponse[]>([]);
  readonly trackings = signal<Types.TrackingResponse[]>([]);

  readonly starting = signal<ReadonlySet<number>>(new Set<number>());
  readonly updating = signal<ReadonlySet<number>>(new Set<number>());
  readonly itemErrors = signal<Record<number, string>>({});
  readonly retryable = signal<ReadonlySet<number>>(new Set<number>());

  readonly admin = this.auth.isAdmin;
  readonly projectTypes = PROJECT_TYPES;
  readonly statuses = STATUSES;
  readonly statusLabels = STATUS_LABELS;
  readonly statusTones = STATUS_TONES;

  readonly showAdminForm = signal(false);
  readonly creating = signal(false);
  readonly createError = signal('');
  readonly adminForm = this.fb.group({
    title: this.fb.nonNullable.control('', [
      Validators.required,
      Validators.maxLength(150),
      Validators.pattern(/\S/),
    ]),
    authority: this.fb.nonNullable.control('', [
      Validators.required,
      Validators.maxLength(150),
      Validators.pattern(/\S/),
    ]),
    projectType: this.fb.nonNullable.control<ProjectType>('SOCIETE', Validators.required),
    estimatedDays: this.fb.control<number | null>(null, [
      Validators.min(1),
      Validators.pattern(/^\d+$/),
    ]),
    description: this.fb.nonNullable.control('', Validators.maxLength(2000)),
    documents: this.fb.nonNullable.control(''),
  });

  readonly items = computed<ProcedureItem[]>(() => {
    const byProcedure = new Map<number, Types.TrackingResponse>();
    for (const tracking of this.trackings()) {
      if (tracking.procedureId != null) byProcedure.set(tracking.procedureId, tracking);
    }
    return this.procedures().map((procedure) => ({
      procedure,
      tracking: procedure.id != null ? (byProcedure.get(procedure.id) ?? null) : null,
    }));
  });
  readonly trackedCount = computed(() => this.items().filter((item) => item.tracking).length);
  readonly completedCount = computed(
    () => this.items().filter((item) => item.tracking?.status === 'COMPLETED').length,
  );

  readonly completing = signal<PendingCompletion | null>(null);
  readonly completePending = signal(false);
  readonly completeError = signal('');
  private readonly completeDialog = viewChild<ElementRef<HTMLDialogElement>>('completeDialog');

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    if (!Number.isSafeInteger(this.projectId) || this.projectId < 1) {
      this.loading.set(false);
      this.loadError.set('Ce projet est introuvable.');
      return;
    }
    this.loading.set(true);
    this.loadError.set('');
    this.itemErrors.set({});
    this.retryable.set(new Set<number>());
    this.projects
      .get(this.projectId)
      .pipe(
        switchMap((project) => {
          this.project.set(project);
          if (!this.showAdminForm()) {
            this.adminForm.controls.projectType.setValue(project.projectType);
          }
          return forkJoin({
            procedures: this.legal.listProcedures({ projectType: project.projectType }),
            trackings: this.legal.listTrackings(this.projectId),
          });
        }),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: ({ procedures, trackings }) => {
          this.procedures.set(procedures);
          this.trackings.set(trackings);
          this.loading.set(false);
        },
        error: (error) => {
          this.loading.set(false);
          this.loadError.set(this.loadMessageFor(error));
        },
      });
  }

  retry(): void {
    this.load();
  }

  isUpdating(tracking: Types.TrackingResponse): boolean {
    return tracking.id != null && this.updating().has(tracking.id);
  }

  startTracking(procedure: Types.ProcedureResponse): void {
    const procedureId = procedure.id;
    if (procedureId == null || this.starting().has(procedureId)) return;
    this.starting.update((ids) => new Set([...ids, procedureId]));
    this.clearItemError(procedureId);
    this.legal
      .createTracking({ projectId: this.projectId, procedureId })
      .pipe(
        finalize(() =>
          this.starting.update((ids) => new Set([...ids].filter((id) => id !== procedureId))),
        ),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (tracking) => {
          this.trackings.update((list) => [
            ...list.filter((item) => item.procedureId !== procedureId),
            tracking,
          ]);
          this.toasts.show('Le suivi de la démarche a été ouvert.');
        },
        error: (error) => {
          const apiError = toApiError(error);
          if (apiError.status === 409) {
            this.toasts.show(
              'Cette démarche est déjà suivie pour ce projet. La liste a été actualisée.',
              'error',
            );
            this.load();
            return;
          }
          if (apiError.status === 404) {
            this.toasts.show(
              'Ce projet ou cette démarche est introuvable. La liste a été actualisée.',
              'error',
            );
            this.load();
            return;
          }
          this.setItemError(
            procedureId,
            this.actionMessage(apiError, 'start'),
            apiError.status === 503,
          );
        },
      });
  }

  onStatusChange(item: ProcedureItem, event: Event): void {
    const select = event.target as HTMLSelectElement;
    const next = select.value as TrackingStatus;
    const tracking = item.tracking;
    const procedureId = item.procedure.id;
    if (!tracking || tracking.id == null || procedureId == null || !STATUSES.includes(next)) {
      return;
    }
    if (tracking.status === next || this.updating().has(tracking.id)) {
      select.value = tracking.status ?? 'NOT_STARTED';
      return;
    }
    if (next === 'COMPLETED') {
      // Le sélecteur reste sur le statut courant tant que l'utilisateur n'a pas confirmé.
      select.value = tracking.status ?? 'NOT_STARTED';
      this.openCompleteDialog(item, tracking);
      return;
    }
    const previous = tracking.status ?? 'NOT_STARTED';
    this.replaceTracking({ ...tracking, status: next });
    this.updating.update((ids) => new Set([...ids, tracking.id as number]));
    this.clearItemError(procedureId);
    this.legal
      .updateTrackingStatus(tracking.id, { status: next })
      .pipe(
        finalize(() =>
          this.updating.update((ids) => new Set([...ids].filter((id) => id !== tracking.id))),
        ),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (saved) => {
          this.replaceTracking(saved);
          this.toasts.show('Le statut de la démarche a été mis à jour.');
        },
        error: (error) => {
          const apiError = toApiError(error);
          this.replaceTracking({ ...tracking, status: previous });
          select.value = previous;
          if (apiError.status === 404) {
            this.toasts.show('Ce suivi est introuvable. La liste a été actualisée.', 'error');
            this.load();
            return;
          }
          this.setItemError(
            procedureId,
            this.actionMessage(apiError, 'status'),
            apiError.status === 503,
          );
        },
      });
  }

  closeCompleteDialog(): void {
    if (this.completePending()) return;
    this.completeDialog()?.nativeElement.close();
  }

  confirmCompletion(): void {
    const pending = this.completing();
    if (!pending || this.completePending()) return;
    const tracking = this.trackings().find((item) => item.id === pending.trackingId);
    if (!tracking) {
      this.closeCompleteDialog();
      return;
    }
    this.completePending.set(true);
    this.completeError.set('');
    this.clearItemError(pending.procedureId);
    this.updating.update((ids) => new Set([...ids, pending.trackingId]));
    this.legal
      .updateTrackingStatus(pending.trackingId, { status: 'COMPLETED' })
      .pipe(
        finalize(() => {
          this.completePending.set(false);
          this.updating.update(
            (ids) => new Set([...ids].filter((id) => id !== pending.trackingId)),
          );
        }),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (saved) => {
          this.replaceTracking(saved);
          this.completeDialog()?.nativeElement.close();
          this.completing.set(null);
          this.toasts.show('La démarche est terminée. La feuille de route sera mise à jour.');
        },
        error: (error) => {
          const apiError = toApiError(error);
          if (apiError.status === 404) {
            this.completeDialog()?.nativeElement.close();
            this.completing.set(null);
            this.toasts.show('Ce suivi est introuvable. La liste a été actualisée.', 'error');
            this.load();
            return;
          }
          this.completeError.set(this.actionMessage(apiError, 'complete'));
        },
      });
  }

  toggleAdminForm(): void {
    if (this.creating()) return;
    this.createError.set('');
    this.showAdminForm.update((open) => !open);
  }

  invalid(field: AdminField): boolean {
    const control = this.adminForm.controls[field];
    return control.invalid && control.touched;
  }

  submitProcedure(): void {
    if (this.creating()) return;
    this.adminForm.markAllAsTouched();
    if (this.adminForm.invalid) return;
    const value = this.adminForm.getRawValue();
    this.createError.set('');
    const documents = this.parseDocuments(value.documents);
    if (documents === null) {
      this.createError.set(
        'Chaque document doit avoir un nom de 150 caractères maximum (un document par ligne).',
      );
      return;
    }
    const request: Types.ProcedureRequest = {
      title: value.title.trim(),
      authority: value.authority.trim(),
      projectType: value.projectType,
      description: value.description.trim() || undefined,
      estimatedDays: value.estimatedDays != null ? Number(value.estimatedDays) : undefined,
      documents,
    };
    this.creating.set(true);
    this.legal
      .createProcedure(request)
      .pipe(
        finalize(() => this.creating.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (created) => {
          this.toasts.show(
            `La démarche « ${created.title ?? request.title} » a été ajoutée au catalogue.`,
          );
          this.showAdminForm.set(false);
          this.adminForm.reset({
            title: '',
            authority: '',
            projectType: this.project()?.projectType ?? 'SOCIETE',
            estimatedDays: null,
            description: '',
            documents: '',
          });
          if (created.id != null && created.projectType === this.project()?.projectType) {
            this.procedures.update((list) =>
              [...list, created].sort((a, b) => (a.title ?? '').localeCompare(b.title ?? '', 'fr')),
            );
          }
        },
        error: (error) => {
          const apiError = toApiError(error);
          this.createError.set(
            apiError.status === 403
              ? 'Vous n’avez pas les droits nécessaires pour ajouter une démarche au catalogue.'
              : apiError.status === 503
                ? 'Le service est temporairement indisponible. Réessayez dans quelques instants.'
                : apiError.message,
          );
        },
      });
  }

  private parseDocuments(raw: string): Types.DocumentDto[] | null {
    const documents: Types.DocumentDto[] = [];
    for (const line of raw.split(/\r?\n/)) {
      const trimmed = line.trim();
      if (!trimmed) continue;
      const [namePart, ...rest] = trimmed.split('|');
      const name = (namePart ?? '').trim();
      if (!name || name.length > 150) return null;
      const flag = (rest.join('|') ?? '').trim().toLowerCase();
      documents.push({ name, mandatory: flag !== 'facultatif' });
    }
    return documents;
  }

  private loadMessageFor(error: unknown): string {
    const apiError = toApiError(error);
    if (apiError.status === 404) {
      return 'Ce projet est introuvable ou ne vous appartient pas.';
    }
    if (apiError.status === 403) {
      return 'Vous n’avez pas accès à ce projet.';
    }
    if (apiError.status === 503) {
      return 'Le service juridique ou la feuille de route est temporairement indisponible. Réessayez dans quelques instants.';
    }
    return errorMessage(error);
  }

  private actionMessage(error: ApiError, action: 'start' | 'status' | 'complete'): string {
    if (error.status === 503) {
      return 'Le service est temporairement indisponible. Réessayez dans quelques instants.';
    }
    if (error.status === 403) {
      return action === 'start'
        ? 'Vous n’avez pas les droits nécessaires pour cette action.'
        : 'Ce suivi ne vous appartient pas : seul son auteur ou un administrateur peut le modifier.';
    }
    return error.message;
  }

  private replaceTracking(updated: Types.TrackingResponse): void {
    this.trackings.update((list) => list.map((item) => (item.id === updated.id ? updated : item)));
  }

  private openCompleteDialog(item: ProcedureItem, tracking: Types.TrackingResponse): void {
    if (tracking.id == null || item.procedure.id == null) return;
    this.completeError.set('');
    this.completing.set({
      procedureId: item.procedure.id,
      trackingId: tracking.id,
      title: item.procedure.title ?? 'Cette démarche',
    });
    this.completeDialog()?.nativeElement.showModal();
  }

  private clearItemError(procedureId: number): void {
    this.itemErrors.update((errors) => {
      if (!(procedureId in errors)) return errors;
      const next = { ...errors };
      delete next[procedureId];
      return next;
    });
    this.retryable.update((ids) => {
      if (!ids.has(procedureId)) return ids;
      return new Set([...ids].filter((id) => id !== procedureId));
    });
  }

  private setItemError(procedureId: number, message: string, canRetry: boolean): void {
    this.itemErrors.update((errors) => ({ ...errors, [procedureId]: message }));
    this.retryable.update((ids) => {
      const next = new Set(ids);
      if (canRetry) next.add(procedureId);
      else next.delete(procedureId);
      return next;
    });
  }
}

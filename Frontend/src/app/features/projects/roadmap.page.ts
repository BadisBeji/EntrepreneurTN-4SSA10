import { Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { ActivatedRoute } from '@angular/router';
import { catchError, finalize, of } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { HlmButton } from '@ui/button';
import { AppIcon } from '../../shared/icon';
import { ErrorState } from '../../shared/error-state';
import { LoadingState } from '../../shared/loading-state';
import { MoneyPipe } from '../../shared/format.pipes';
import { ToastService } from '../../shared/toast.service';
import { errorMessage } from '../../core/http/api-error';
import { ProjectsApi } from './data/projects.api';
import {
  Dashboard,
  Domain,
  DOMAIN_LABELS,
  LEGAL_FORM_LABELS,
  PHASE_LABELS,
  Roadmap,
  STATUS_LABELS,
  Step,
  StepStatus,
} from './data/projects.models';
import { NODE_HEIGHT, NODE_WIDTH, layoutRoadmap, phaseOf } from './data/roadmap-layout';

type View = 'graph' | 'list';

@Component({
  selector: 'app-roadmap-page',
  imports: [HlmButton, AppIcon, ErrorState, LoadingState, MoneyPipe],
  templateUrl: './roadmap.page.html',
})
export class RoadmapPage implements OnInit {
  private readonly api = inject(ProjectsApi);
  private readonly toasts = inject(ToastService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly id = Number(inject(ActivatedRoute).parent?.snapshot.paramMap.get('projectId'));
  readonly roadmap = signal<Roadmap | null>(null);
  readonly dashboard = signal<Dashboard | null>(null);
  readonly loading = signal(true);
  readonly regenerating = signal(false);
  readonly error = signal('');
  readonly dashboardError = signal('');
  readonly dashboardLoading = signal(false);
  readonly updating = signal<ReadonlySet<number>>(new Set<number>());
  readonly stepErrors = signal<Record<number, string>>({});
  readonly view = signal<View>('graph');
  readonly selectedId = signal<number | null>(null);

  readonly domains: Domain[] = ['LEGAL', 'FINANCE', 'MARKETING'];
  readonly domainLabels = DOMAIN_LABELS;
  readonly phaseLabels = PHASE_LABELS;
  readonly statusLabels = STATUS_LABELS;
  readonly legalFormLabels = LEGAL_FORM_LABELS;
  readonly statuses: StepStatus[] = ['TODO', 'IN_PROGRESS', 'DONE'];
  readonly nodeWidth = NODE_WIDTH;
  readonly nodeHeight = NODE_HEIGHT;

  readonly steps = computed(() => this.roadmap()?.steps ?? []);
  readonly done = computed(() => this.steps().filter((step) => step.status === 'DONE').length);
  readonly total = computed(() => this.steps().length);
  readonly progress = computed(() =>
    this.total() ? Math.round((this.done() * 100) / this.total()) : 0,
  );
  readonly layout = computed(() => layoutRoadmap(this.steps()));
  readonly selected = computed(
    () => this.steps().find((step) => step.id === this.selectedId()) ?? null,
  );
  private readonly byCode = computed(
    () =>
      new Map(
        this.steps()
          .filter((s) => s.code)
          .map((s) => [s.code as string, s]),
      ),
  );
  /** Étapes dont tous les prérequis sont terminés : ce sur quoi avancer maintenant. */
  readonly nextSteps = computed(() =>
    this.steps()
      .filter((step) => step.status !== 'DONE')
      .filter((step) =>
        step.prerequisites.every((code) => {
          const prerequisite = this.byCode().get(code);
          return !prerequisite || prerequisite.status === 'DONE';
        }),
      )
      .slice(0, 4),
  );
  readonly toVerifyCount = computed(() => this.steps().filter((step) => step.toVerify).length);

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    if (this.updating().size) return;
    this.loading.set(true);
    this.error.set('');
    this.dashboardError.set('');
    this.stepErrors.set({});
    // Les étapes s'affichent dès qu'elles arrivent ; le bilan (appel à finance-service, parfois lent
    // ou indisponible) se charge à part et ne retarde jamais la feuille de route.
    this.api
      .roadmap(this.id)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (roadmap) => {
          this.roadmap.set(roadmap);
          this.loading.set(false);
        },
        error: (error) => {
          this.error.set(errorMessage(error));
          this.loading.set(false);
        },
      });
    this.dashboardLoading.set(true);
    this.api
      .dashboard(this.id)
      .pipe(
        catchError((error) => {
          this.dashboardError.set(errorMessage(error));
          return of(null);
        }),
        finalize(() => this.dashboardLoading.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe((dashboard) => this.dashboard.set(dashboard));
  }

  /** Recalcule le plan depuis les informations actuelles du projet, sans perdre les statuts. */
  regenerate(): void {
    if (this.regenerating() || this.updating().size) return;
    this.regenerating.set(true);
    this.api
      .regenerate(this.id)
      .pipe(
        finalize(() => this.regenerating.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (result) => {
          this.roadmap.set(result.roadmap);
          if (!result.roadmap.steps.some((step) => step.id === this.selectedId())) {
            this.selectedId.set(null);
          }
          this.toasts.show(
            result.added || result.removed
              ? `Feuille de route mise à jour : ${result.added} étape(s) ajoutée(s), ${result.removed} retirée(s).`
              : 'La feuille de route était déjà à jour.',
          );
        },
        error: (error) => this.toasts.show(errorMessage(error)),
      });
  }

  setView(view: View): void {
    this.view.set(view);
  }

  select(step: Step | null): void {
    this.selectedId.set(step && step.id !== this.selectedId() ? step.id : null);
  }

  selectByCode(code: string): void {
    const step = this.byCode().get(code);
    if (step) this.selectedId.set(step.id);
  }

  stepByCode(code: string): Step | undefined {
    return this.byCode().get(code);
  }

  /** Un lien est mis en avant quand il touche l'étape sélectionnée. */
  related(from: number, to: number): boolean {
    const selected = this.selectedId();
    return selected !== null && (from === selected || to === selected);
  }

  phaseLabel(step: Step): string {
    return this.phaseLabels[phaseOf(step)];
  }

  stepsFor(domain: Domain): Step[] {
    return this.steps().filter((step) => step.domain === domain);
  }

  completedFor(domain: Domain): number {
    return this.stepsFor(domain).filter((step) => step.status === 'DONE').length;
  }

  nodeLabel(step: Step, waiting: boolean): string {
    return `${step.title}. ${this.domainLabels[step.domain]}, ${this.statusLabels[step.status]}${
      waiting ? ', en attente d’une étape précédente' : ''
    }.`;
  }

  changeStatus(step: Step, event: Event): void {
    const status = (event.target as HTMLSelectElement).value as StepStatus;
    if (!this.statuses.includes(status) || status === step.status || this.updating().has(step.id))
      return;
    this.setStep({ ...step, status });
    this.updating.update((ids) => new Set([...ids, step.id]));
    this.stepErrors.update((errors) => {
      const next = { ...errors };
      delete next[step.id];
      return next;
    });
    this.api
      .updateStatus(step.id, status)
      .pipe(
        finalize(() =>
          this.updating.update((ids) => new Set([...ids].filter((id) => id !== step.id))),
        ),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (saved) => {
          this.setStep(saved);
          this.toasts.show('Le statut de l’étape a été mis à jour.');
        },
        error: (error) => {
          this.setStep(step);
          this.stepErrors.update((errors) => ({ ...errors, [step.id]: errorMessage(error) }));
        },
      });
  }

  private setStep(step: Step): void {
    this.roadmap.update((roadmap) =>
      roadmap
        ? {
            ...roadmap,
            steps: roadmap.steps.map((current) => (current.id === step.id ? step : current)),
          }
        : roadmap,
    );
  }
}

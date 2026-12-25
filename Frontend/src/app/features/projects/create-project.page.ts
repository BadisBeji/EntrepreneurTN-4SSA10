import { Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { finalize, of, switchMap } from 'rxjs';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import { HlmButton } from '@ui/button';
import { HlmInput } from '@ui/input';
import { HlmLabel } from '@ui/label';
import { PageHeader } from '../../shared/page-header';
import { AppIcon } from '../../shared/icon';
import { LoadingState } from '../../shared/loading-state';
import { ErrorState } from '../../shared/error-state';
import { ToastService } from '../../shared/toast.service';
import { errorMessage } from '../../core/http/api-error';
import { ProjectsApi } from './data/projects.api';
import {
  LEGAL_FORMS,
  LegalForm,
  PROJECT_TYPES,
  Project,
  ProjectRequest,
  ProjectType,
  SECTOR_SUGGESTIONS,
} from './data/projects.models';

/** Champs qui changent la feuille de route : s'ils sont modifiés, on propose de la recalculer. */
const PLAN_FIELDS = ['sector', 'activity', 'projectType', 'legalForm'] as const;

/** Création (/projets/nouveau) et modification (/projets/:projectId/modifier) d'un projet. */
@Component({
  selector: 'app-create-project-page',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    HlmButton,
    HlmInput,
    HlmLabel,
    PageHeader,
    AppIcon,
    LoadingState,
    ErrorState,
  ],
  templateUrl: './create-project.page.html',
})
export class CreateProjectPage implements OnInit {
  private readonly api = inject(ProjectsApi);
  private readonly router = inject(Router);
  private readonly toasts = inject(ToastService);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly editedId = Number(
    inject(ActivatedRoute, { optional: true })?.snapshot.paramMap.get('projectId') ?? NaN,
  );
  readonly editing = Number.isSafeInteger(this.editedId) && this.editedId > 0;
  readonly types = PROJECT_TYPES;
  readonly sectorSuggestions = SECTOR_SUGGESTIONS;
  readonly pending = signal(false);
  readonly loading = signal(this.editing);
  readonly loadError = signal('');
  readonly error = signal('');
  private original: ProjectRequest | null = null;

  readonly form = inject(FormBuilder).nonNullable.group({
    name: ['', [Validators.required, Validators.maxLength(255), Validators.pattern(/\S/)]],
    sector: ['', [Validators.required, Validators.maxLength(255), Validators.pattern(/\S/)]],
    activity: ['', Validators.maxLength(1000)],
    region: ['', Validators.maxLength(255)],
    projectType: ['INDIVIDUEL' as ProjectType, Validators.required],
    legalForm: [null as LegalForm | null],
    regenerate: [true],
  });

  private readonly type = toSignal(this.form.controls.projectType.valueChanges, {
    initialValue: this.form.controls.projectType.value,
  });
  private readonly values = toSignal(this.form.valueChanges, { initialValue: this.form.value });
  readonly legalForms = computed(() => LEGAL_FORMS[this.type()]);
  /** En modification : vrai si un champ qui influence la feuille de route a changé. */
  readonly planChanged = computed(() => {
    this.values();
    if (!this.original) return false;
    const current = this.request();
    return PLAN_FIELDS.some((field) => (current[field] ?? '') !== (this.original![field] ?? ''));
  });

  constructor() {
    // Une forme juridique n'a de sens que pour certains types : on la réinitialise si elle ne convient plus.
    this.form.controls.projectType.valueChanges
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe((type) => {
        const form = this.form.controls.legalForm.value;
        if (form && !LEGAL_FORMS[type].some((option) => option.value === form)) {
          this.form.controls.legalForm.setValue(null);
        }
      });
  }

  ngOnInit(): void {
    if (this.editing) this.load();
  }

  load(): void {
    this.loading.set(true);
    this.loadError.set('');
    this.api
      .get(this.editedId)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (project) => {
          this.fill(project);
          this.loading.set(false);
        },
        error: (error) => {
          this.loadError.set(errorMessage(error));
          this.loading.set(false);
        },
      });
  }

  invalid(field: 'name' | 'sector' | 'activity' | 'region'): boolean {
    const control = this.form.controls[field];
    return control.invalid && control.touched;
  }

  cancel(): void {
    if (this.pending()) return;
    void this.router.navigate(this.editing ? ['/projets', this.editedId] : ['/projets']);
  }

  submit(): void {
    if (this.pending()) return;
    this.form.markAllAsTouched();
    if (this.form.invalid) return;
    this.pending.set(true);
    this.error.set('');
    const request = this.request();
    const regenerate = this.editing && this.planChanged() && this.form.controls.regenerate.value;
    const save$ = this.editing ? this.api.update(this.editedId, request) : this.api.create(request);
    save$
      .pipe(
        switchMap((project) =>
          regenerate
            ? this.api.regenerate(project.id).pipe(switchMap((result) => of({ project, result })))
            : of({ project, result: null }),
        ),
        finalize(() => this.pending.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: ({ project, result }) => {
          if (!this.editing) {
            this.toasts.show('Votre projet a été créé.');
          } else if (result) {
            this.toasts.show(
              `Projet enregistré. Feuille de route mise à jour : ${result.added} étape(s) ajoutée(s), ${result.removed} retirée(s).`,
            );
          } else {
            this.toasts.show('Le projet a été enregistré.');
          }
          void this.router.navigate(['/projets', project.id, 'feuille-de-route']);
        },
        error: (error) => this.error.set(errorMessage(error)),
      });
  }

  private request(): ProjectRequest {
    const value = this.form.getRawValue();
    return {
      name: value.name.trim(),
      sector: value.sector.trim(),
      activity: value.activity.trim(),
      region: value.region.trim(),
      projectType: value.projectType,
      legalForm: value.legalForm,
    };
  }

  private fill(project: Project): void {
    this.form.setValue({
      name: project.name,
      sector: project.sector,
      activity: project.activity ?? '',
      region: project.region ?? '',
      projectType: project.projectType,
      legalForm: project.legalForm,
      regenerate: true,
    });
    this.original = this.request();
  }
}

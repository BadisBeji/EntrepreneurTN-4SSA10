import {
  Component,
  DestroyRef,
  ElementRef,
  effect,
  inject,
  input,
  signal,
  viewChild,
} from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { finalize } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { HlmButton } from '@ui/button';
import { AppIcon } from '../../shared/icon';
import { AppDatePipe } from '../../shared/format.pipes';
import { StatusBadge } from '../../shared/status-badge';
import { PageHeader } from '../../shared/page-header';
import { ErrorState } from '../../shared/error-state';
import { LoadingState } from '../../shared/loading-state';
import { ToastService } from '../../shared/toast.service';
import { errorMessage } from '../../core/http/api-error';
import { ProjectsApi } from './data/projects.api';
import { LEGAL_FORM_LABELS, PROJECT_TYPES, Project } from './data/projects.models';
@Component({
  selector: 'app-project-shell',
  imports: [
    RouterLink,
    RouterLinkActive,
    RouterOutlet,
    HlmButton,
    AppIcon,
    AppDatePipe,
    StatusBadge,
    PageHeader,
    ErrorState,
    LoadingState,
  ],
  templateUrl: './project-shell.html',
})
export class ProjectShell {
  private readonly api = inject(ProjectsApi);
  private readonly router = inject(Router);
  private readonly toasts = inject(ToastService);
  private readonly destroyRef = inject(DestroyRef);
  readonly projectId = input.required<string>();
  readonly project = signal<Project | null>(null);
  readonly loading = signal(true);
  readonly error = signal('');
  readonly deleting = signal(false);
  readonly deleteError = signal('');
  readonly legalFormLabels = LEGAL_FORM_LABELS;
  private readonly reload = signal(0);
  private readonly deleteDialog = viewChild<ElementRef<HTMLDialogElement>>('deleteDialog');
  constructor() {
    effect((onCleanup) => {
      this.reload();
      const id = Number(this.projectId());
      this.loading.set(true);
      this.error.set('');
      if (!Number.isSafeInteger(id) || id < 1) {
        this.error.set('Ce projet est introuvable.');
        this.loading.set(false);
        return;
      }
      const subscription = this.api.get(id).subscribe({
        next: (project) => {
          this.project.set(project);
          this.loading.set(false);
        },
        error: (error) => {
          this.error.set(errorMessage(error));
          this.loading.set(false);
        },
      });
      onCleanup(() => subscription.unsubscribe());
    });
  }
  retry(): void {
    this.reload.update((value) => value + 1);
  }
  typeLabel(project: Project): string {
    return (
      PROJECT_TYPES.find((type) => type.value === project.projectType)?.label ?? project.projectType
    );
  }
  askDelete(): void {
    this.deleteError.set('');
    this.deleteDialog()?.nativeElement.showModal();
  }
  closeDelete(): void {
    if (!this.deleting()) this.deleteDialog()?.nativeElement.close();
  }
  confirmDelete(): void {
    const project = this.project();
    if (!project || this.deleting()) return;
    this.deleting.set(true);
    this.deleteError.set('');
    this.api
      .remove(project.id)
      .pipe(
        finalize(() => this.deleting.set(false)),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: () => {
          this.deleteDialog()?.nativeElement.close();
          this.toasts.show(`Le projet « ${project.name} » a été supprimé.`);
          void this.router.navigate(['/projets']);
        },
        error: (error) => this.deleteError.set(errorMessage(error)),
      });
  }
}

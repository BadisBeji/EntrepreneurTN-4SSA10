import { DestroyRef, inject, Injectable, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { catchError, forkJoin, map, of, switchMap } from 'rxjs';
import { errorMessage } from '../../../core/http/api-error';
import { ProjectsApi } from './projects.api';
import { ProjectWithProgress } from './projects.models';
@Injectable()
export class ProjectsStore {
  private readonly api = inject(ProjectsApi);
  private readonly destroyRef = inject(DestroyRef);
  readonly projects = signal<ProjectWithProgress[]>([]);
  readonly loading = signal(true);
  readonly error = signal('');
  load(): void {
    this.loading.set(true);
    this.error.set('');
    this.api
      .list()
      .pipe(
        switchMap((projects) =>
          projects.length
            ? forkJoin(
                projects.map((project) =>
                  this.api.roadmap(project.id).pipe(
                    map(
                      (roadmap) => ({ project, progress: roadmap.progress }) as ProjectWithProgress,
                    ),
                    catchError(() => of({ project, progress: null } as ProjectWithProgress)),
                  ),
                ),
              )
            : of([]),
        ),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (projects) => {
          this.projects.set(projects);
          this.loading.set(false);
        },
        error: (error) => {
          this.error.set(errorMessage(error));
          this.loading.set(false);
        },
      });
  }
}

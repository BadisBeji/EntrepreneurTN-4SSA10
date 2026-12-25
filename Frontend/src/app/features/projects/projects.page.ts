import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { HlmButton } from '@ui/button';
import { HlmInput } from '@ui/input';
import { AppIcon } from '../../shared/icon';
import { PageHeader } from '../../shared/page-header';
import { EmptyState } from '../../shared/empty-state';
import { ErrorState } from '../../shared/error-state';
import { LoadingState } from '../../shared/loading-state';
import { AppDatePipe } from '../../shared/format.pipes';
import { StatusBadge } from '../../shared/status-badge';
import { ProjectsStore } from './data/projects.store';
import { PROJECT_TYPES, ProjectType } from './data/projects.models';
@Component({
  selector: 'app-projects-page',
  providers: [ProjectsStore],
  imports: [
    RouterLink,
    HlmButton,
    HlmInput,
    AppIcon,
    PageHeader,
    EmptyState,
    ErrorState,
    LoadingState,
    AppDatePipe,
    StatusBadge,
  ],
  templateUrl: './projects.page.html',
})
export class ProjectsPage implements OnInit {
  readonly store = inject(ProjectsStore);
  readonly search = signal('');
  readonly filtered = computed(() => {
    const needle = this.normalized(this.search());
    return this.store
      .projects()
      .filter((item) =>
        this.normalized(
          item.project.name + ' ' + item.project.sector + ' ' + item.project.region,
        ).includes(needle),
      );
  });
  ngOnInit(): void {
    this.store.load();
  }
  onSearch(event: Event): void {
    this.search.set((event.target as HTMLInputElement).value);
  }
  typeLabel(type: ProjectType): string {
    return PROJECT_TYPES.find((option) => option.value === type)?.label ?? type;
  }
  private normalized(value: string): string {
    return value
      .normalize('NFD')
      .replace(/\p{Diacritic}/gu, '')
      .toLocaleLowerCase('fr');
  }
}

import { Component, OnInit, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { HlmButton } from '@ui/button';
import { AppIcon } from '../../shared/icon';
import { PageHeader } from '../../shared/page-header';
import { EmptyState } from '../../shared/empty-state';
import { ErrorState } from '../../shared/error-state';
import { LoadingState } from '../../shared/loading-state';
import { AppDatePipe } from '../../shared/format.pipes';
import { ProjectsStore } from '../projects/data/projects.store';
@Component({
  selector: 'app-home-page',
  providers: [ProjectsStore],
  imports: [
    RouterLink,
    HlmButton,
    AppIcon,
    PageHeader,
    EmptyState,
    ErrorState,
    LoadingState,
    AppDatePipe,
  ],
  templateUrl: './home.page.html',
})
export class HomePage implements OnInit {
  readonly store = inject(ProjectsStore);
  ngOnInit(): void {
    this.store.load();
  }
}

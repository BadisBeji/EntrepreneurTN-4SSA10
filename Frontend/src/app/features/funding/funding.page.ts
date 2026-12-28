import { Component } from '@angular/core';
import { PageHeader } from '../../shared/page-header';
import { EmptyState } from '../../shared/empty-state';
@Component({
  selector: 'app-funding-page',
  imports: [PageHeader, EmptyState],
  template:
    '<app-page-header title="Funding" [headingLevel]="2" /><app-empty-state title="Funding" description="Cette section sera disponible prochainement." />',
})
export class FundingPage {}

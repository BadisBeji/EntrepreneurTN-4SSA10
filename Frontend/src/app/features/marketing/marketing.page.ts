import { Component } from '@angular/core';
import { PageHeader } from '../../shared/page-header';
import { EmptyState } from '../../shared/empty-state';
@Component({
  selector: 'app-marketing-page',
  imports: [PageHeader, EmptyState],
  template:
    '<app-page-header title="Marketing" [headingLevel]="2" /><app-empty-state title="Marketing" description="Cette section sera disponible prochainement." />',
})
export class MarketingPage {}

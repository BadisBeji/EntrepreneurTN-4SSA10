import { Component } from '@angular/core';
import { PageHeader } from '../../shared/page-header';
import { EmptyState } from '../../shared/empty-state';
@Component({
  selector: 'app-finance-page',
  imports: [PageHeader, EmptyState],
  template:
    '<app-page-header title="Finance" [headingLevel]="2" /><app-empty-state title="Finance" description="Cette section sera disponible prochainement." />',
})
export class FinancePage {}

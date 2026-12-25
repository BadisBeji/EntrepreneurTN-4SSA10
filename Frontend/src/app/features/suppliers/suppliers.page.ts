import { Component } from '@angular/core';
import { PageHeader } from '../../shared/page-header';
import { EmptyState } from '../../shared/empty-state';
@Component({
  selector: 'app-suppliers-page',
  imports: [PageHeader, EmptyState],
  template:
    '<app-page-header title="Fournisseurs" [headingLevel]="2" /><app-empty-state title="Fournisseurs" description="Cette section sera disponible prochainement." />',
})
export class SuppliersPage {}

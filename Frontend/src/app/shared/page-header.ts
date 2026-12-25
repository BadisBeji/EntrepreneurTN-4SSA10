import { Component, input } from '@angular/core';
@Component({
  selector: 'app-page-header',
  template:
    '<header class="page-header"><div>@if (headingLevel() === 1) {<h1 tabindex="-1">{{ title() }}</h1>} @else {<h2 tabindex="-1">{{ title() }}</h2>}@if (description()) {<p class="page-description">{{ description() }}</p>}</div><div class="page-actions"><ng-content /></div></header>',
})
export class PageHeader {
  readonly title = input.required<string>();
  readonly description = input('');
  readonly headingLevel = input<1 | 2>(1);
}

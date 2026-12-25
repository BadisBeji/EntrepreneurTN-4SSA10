import { Component, input } from '@angular/core';
import { AppIcon, IconName } from './icon';
@Component({
  selector: 'app-empty-state',
  imports: [AppIcon],
  template:
    '<section class="empty-state"><div class="empty-icon"><app-icon [name]="icon()" [size]="28" /></div><h2>{{ title() }}</h2><p>{{ description() }}</p><div class="empty-actions"><ng-content /></div></section>',
})
export class EmptyState {
  readonly title = input.required<string>();
  readonly description = input.required<string>();
  readonly icon = input<IconName>('folder');
}

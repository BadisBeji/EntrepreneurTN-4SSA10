import { Component, input } from '@angular/core';
import { HlmBadge } from '@ui/badge';
@Component({
  selector: 'app-status-badge',
  imports: [HlmBadge],
  template:
    '<span hlmBadge variant="outline" class="status-badge" [attr.data-tone]="tone()">{{ label() }}</span>',
})
export class StatusBadge {
  readonly label = input.required<string>();
  readonly tone = input<'neutral' | 'success' | 'warning'>('neutral');
}

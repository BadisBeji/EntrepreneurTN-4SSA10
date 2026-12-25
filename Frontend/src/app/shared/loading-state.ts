import { Component, input } from '@angular/core';
import { HlmSkeleton } from '@ui/skeleton';
@Component({
  selector: 'app-loading-state',
  imports: [HlmSkeleton],
  template:
    '<div class="loading-state" role="status" [attr.aria-label]="label()"><span class="sr-only">{{ label() }}</span>@for (row of [1,2,3]; track row) {<div class="loading-row"><span hlmSkeleton class="loading-dot"></span><div class="loading-lines"><span hlmSkeleton class="loading-line"></span><span hlmSkeleton class="loading-line short"></span></div></div>}</div>',
})
export class LoadingState {
  readonly label = input('Chargement en cours…');
}

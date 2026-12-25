import { Component, input, output } from '@angular/core';
import { HlmButton } from '@ui/button';
import { AppIcon } from './icon';
@Component({
  selector: 'app-error-state',
  imports: [HlmButton, AppIcon],
  template:
    '<section class="error-state" role="alert"><app-icon name="warning" [size]="24" /><div><h2>Le chargement a échoué</h2><p>{{ message() }}</p><button hlmBtn variant="outline" type="button" (click)="retry.emit()"><app-icon name="refresh" [size]="16" />Réessayer</button></div></section>',
})
export class ErrorState {
  readonly message = input.required<string>();
  readonly retry = output<void>();
}

import { Component, inject } from '@angular/core';
import { ToastService } from '../../shared/toast.service';
import { AppIcon } from '../../shared/icon';
@Component({
  selector: 'app-toast-outlet',
  imports: [AppIcon],
  template:
    '<div class="toast-stack" aria-live="polite" aria-atomic="false">@for (toast of toasts.items(); track toast.id) {<div class="toast" [attr.data-kind]="toast.kind"><app-icon [name]="toast.kind === \'success\' ? \'success\' : \'warning\'" /><p>{{ toast.message }}</p><button type="button" class="icon-button" aria-label="Fermer la notification" (click)="toasts.dismiss(toast.id)"><app-icon name="close" [size]="16" /></button></div>}</div>',
})
export class ToastOutlet {
  protected readonly toasts = inject(ToastService);
}

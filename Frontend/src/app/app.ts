import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { ToastOutlet } from './ui/toast/toast-outlet';

@Component({
  imports: [RouterOutlet, ToastOutlet],
  selector: 'app-root',
  template: '<router-outlet /><app-toast-outlet />',
})
export class App {}

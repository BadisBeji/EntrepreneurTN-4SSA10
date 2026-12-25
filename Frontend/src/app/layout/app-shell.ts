import { Component, ElementRef, computed, inject, signal, viewChild } from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter, map } from 'rxjs';
import { toSignal } from '@angular/core/rxjs-interop';
import { AuthService } from '../core/auth/auth.service';
import { AppIcon } from '../shared/icon';
@Component({
  selector: 'app-shell',
  imports: [NgTemplateOutlet, RouterOutlet, RouterLink, RouterLinkActive, AppIcon],
  templateUrl: './app-shell.html',
})
export class AppShell {
  protected readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly drawer = viewChild.required<ElementRef<HTMLDialogElement>>('drawer');
  readonly menuOpen = signal(false);
  private readonly url = toSignal(
    this.router.events.pipe(
      filter((event) => event instanceof NavigationEnd),
      map(() => this.router.url),
    ),
    { initialValue: this.router.url },
  );
  readonly section = computed(() =>
    this.url().startsWith('/projets')
      ? 'Projets'
      : this.url().startsWith('/profil')
        ? 'Profil'
        : 'Accueil',
  );
  openMenu(): void {
    this.menuOpen.set(true);
    this.drawer().nativeElement.showModal();
  }
  closeMenu(): void {
    this.drawer().nativeElement.close();
    this.menuOpen.set(false);
  }
  focusContent(): void {
    requestAnimationFrame(() => document.querySelector<HTMLElement>('#main-content h1')?.focus());
  }
}

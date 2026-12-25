import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { HlmButton } from '@ui/button';
import { PageHeader } from './page-header';
import { EmptyState } from './empty-state';
@Component({
  selector: 'app-not-found-page',
  imports: [RouterLink, HlmButton, PageHeader, EmptyState],
  template:
    '<app-page-header title="Page introuvable" /><app-empty-state title="Cette page n’est pas disponible" description="Vérifiez l’adresse ou revenez à vos projets."><a hlmBtn routerLink="/projets">Retrouver mes projets</a></app-empty-state>',
})
export class NotFoundPage {}

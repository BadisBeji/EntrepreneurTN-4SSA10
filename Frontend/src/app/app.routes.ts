import { Routes } from '@angular/router';
import { authGuard, guestGuard } from './core/auth/auth.guards';

export const routes: Routes = [
  {
    path: 'connexion',
    canActivate: [guestGuard],
    title: 'Connexion · EntrepreneurTN',
    loadComponent: () => import('./features/auth/login.page').then((module) => module.LoginPage),
  },
  {
    path: 'inscription',
    canActivate: [guestGuard],
    title: 'Créer un compte · EntrepreneurTN',
    loadComponent: () =>
      import('./features/auth/register.page').then((module) => module.RegisterPage),
  },
  {
    path: '',
    canActivate: [authGuard],
    loadComponent: () => import('./layout/app-shell').then((module) => module.AppShell),
    children: [
      {
        path: '',
        pathMatch: 'full',
        title: 'Accueil · EntrepreneurTN',
        loadComponent: () => import('./features/home/home.page').then((module) => module.HomePage),
      },
      {
        path: 'projets',
        loadChildren: () =>
          import('./features/projects/projects.routes').then((module) => module.PROJECT_ROUTES),
      },
      {
        path: 'profil',
        title: 'Mon profil · EntrepreneurTN',
        loadComponent: () =>
          import('./features/profile/profile.page').then((module) => module.ProfilePage),
      },
      {
        path: '**',
        title: 'Page introuvable · EntrepreneurTN',
        loadComponent: () =>
          import('./shared/not-found.page').then((module) => module.NotFoundPage),
      },
    ],
  },
];

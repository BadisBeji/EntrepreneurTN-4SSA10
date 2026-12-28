import { Routes } from '@angular/router';
export const PROJECT_ROUTES: Routes = [
  {
    path: '',
    pathMatch: 'full',
    title: 'Mes projets · EntrepreneurTN',
    loadComponent: () => import('./projects.page').then((module) => module.ProjectsPage),
  },
  {
    path: 'nouveau',
    title: 'Créer un projet · EntrepreneurTN',
    loadComponent: () => import('./create-project.page').then((module) => module.CreateProjectPage),
  },
  {
    path: ':projectId/modifier',
    title: 'Modifier le projet · EntrepreneurTN',
    loadComponent: () => import('./create-project.page').then((module) => module.CreateProjectPage),
  },
  {
    path: ':projectId',
    title: 'Projet · EntrepreneurTN',
    loadComponent: () => import('./project-shell').then((module) => module.ProjectShell),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'feuille-de-route' },
      {
        path: 'feuille-de-route',
        title: 'Feuille de route · EntrepreneurTN',
        loadComponent: () => import('./roadmap.page').then((module) => module.RoadmapPage),
      },
      {
        path: 'juridique',
        loadChildren: () => import('../legal/legal.routes').then((module) => module.LEGAL_ROUTES),
      },
      {
        path: 'finance',
        loadChildren: () =>
          import('../finance/finance.routes').then((module) => module.FINANCE_ROUTES),
      },
      {
        path: 'marketing',
        loadChildren: () =>
          import('../marketing/marketing.routes').then((module) => module.MARKETING_ROUTES),
      },
      {
        path: 'fournisseurs',
        loadChildren: () =>
          import('../suppliers/suppliers.routes').then((module) => module.SUPPLIERS_ROUTES),
      },
      {
        path: 'funding',
        loadChildren: () =>
          import('../funding/funding.routes').then((module) => module.FUNDING_ROUTES),
      },
    ],
  },
];

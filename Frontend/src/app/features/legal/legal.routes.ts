import { Routes } from '@angular/router';
export const LEGAL_ROUTES: Routes = [
  {
    path: '',
    title: 'Juridique · EntrepreneurTN',
    loadComponent: () => import('./legal.page').then((module) => module.LegalPage),
  },
];

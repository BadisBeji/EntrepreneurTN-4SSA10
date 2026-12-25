import { Routes } from '@angular/router';
export const FINANCE_ROUTES: Routes = [
  {
    path: '',
    title: 'Finance · EntrepreneurTN',
    loadComponent: () => import('./finance.page').then((module) => module.FinancePage),
  },
];

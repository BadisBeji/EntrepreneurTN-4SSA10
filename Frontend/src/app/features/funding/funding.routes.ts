import { Routes } from '@angular/router';
export const FUNDING_ROUTES: Routes = [
  {
    path: '',
    title: 'Funding · EntrepreneurTN',
    loadComponent: () => import('./funding.page').then((module) => module.FundingPage),
  },
];

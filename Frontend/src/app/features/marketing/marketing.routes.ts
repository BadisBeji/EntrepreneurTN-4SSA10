import { Routes } from '@angular/router';
export const MARKETING_ROUTES: Routes = [
  {
    path: '',
    title: 'Marketing · EntrepreneurTN',
    loadComponent: () => import('./marketing.page').then((module) => module.MarketingPage),
  },
];

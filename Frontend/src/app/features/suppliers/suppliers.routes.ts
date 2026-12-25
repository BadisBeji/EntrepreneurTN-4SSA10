import { Routes } from '@angular/router';
export const SUPPLIERS_ROUTES: Routes = [
  {
    path: '',
    title: 'Fournisseurs · EntrepreneurTN',
    loadComponent: () => import('./suppliers.page').then((module) => module.SuppliersPage),
  },
];

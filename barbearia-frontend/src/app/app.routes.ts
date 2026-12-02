
import { Routes } from '@angular/router';
import { authGuard } from './guards/auth-guard';

export const routes: Routes = [
  {
    path: '',
    title: 'Alquimista Barbearia | Agendamento online',
    loadComponent: () =>
      import('./pages/agendamento/agendamento').then(m => m.Agendamento)
  },
  {
    path: 'admin/login',
    title: 'Alquimista Barbearia | Painel Administrativo',
    loadComponent: () =>
      import('./pages/login/login').then(m => m.Login)
  },
  {
    path: 'admin/painel',
    title: 'Alquimista Barbearia | Painel Administrativo',
    loadComponent: () =>
      import('./pages/admin/admin').then(m => m.Admin),
    canActivate: [authGuard]
  },
  {
    path: '**',
    redirectTo: ''
  }
];

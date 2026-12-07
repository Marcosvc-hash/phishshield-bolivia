import { Routes } from '@angular/router';
import { authGuard, invitadoGuard } from './core/auth/auth.guard';

/**
 * Rutas del TQA. Las paginas se cargan bajo demanda (loadComponent), igual
 * que en PhishShield. Todo menos el login exige sesion (authGuard).
 */
export const routes: Routes = [
  {
    path: 'login',
    title: 'Iniciar sesión',
    canActivate: [invitadoGuard],
    loadComponent: () => import('./paginas/login/login').then((m) => m.Login),
  },
  {
    path: '',
    canActivate: [authGuard],
    loadComponent: () => import('./layout/marco').then((m) => m.Marco),
    children: [
      {
        path: '',
        title: 'Centro de Pruebas',
        loadComponent: () => import('./paginas/qa/qa').then((m) => m.Qa),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];

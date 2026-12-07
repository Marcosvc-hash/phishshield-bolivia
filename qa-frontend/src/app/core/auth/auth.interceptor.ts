import { HttpErrorResponse, HttpInterceptorFn } from '@angular/common/http';
import { inject } from '@angular/core';
import { Router } from '@angular/router';
import { catchError, throwError } from 'rxjs';
import { API_URL } from '../api';
import { AuthService } from './auth.service';

/** El login es la unica ruta que no lleva token: es la que sirve para obtenerlo. */
const RUTA_LOGIN = '/auth/login';

/**
 * Se ejecuta en cada peticion HTTP (≈ un DelegatingHandler de HttpClient en .NET):
 *  1. Si va a qa-backend, le agrega "Authorization: Bearer <token>".
 *  2. Si qa-backend responde 401 (el token vencio o no es valido), borra la
 *     sesion y manda al login recordando la pagina. No hay refresco.
 */
export const authInterceptor: HttpInterceptorFn = (peticion, siguiente) => {
  if (!peticion.url.startsWith(API_URL) || peticion.url.includes(RUTA_LOGIN)) {
    return siguiente(peticion);
  }

  const auth = inject(AuthService);
  const router = inject(Router);
  const token = auth.tokenAcceso();
  const conToken = token ? peticion.clone({ setHeaders: { Authorization: `Bearer ${token}` } }) : peticion;

  return siguiente(conToken).pipe(
    catchError((error: unknown) => {
      if (error instanceof HttpErrorResponse && error.status === 401) {
        auth.limpiar();
        router.navigate(['/login'], { queryParams: { volver: router.url } });
      }
      return throwError(() => error);
    }));
};

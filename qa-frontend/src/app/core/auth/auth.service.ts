import { Injectable, computed, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Router } from '@angular/router';
import { Observable, map, tap } from 'rxjs';
import { API_URL } from '../api';
import { LoginResponse, SesionTqa } from './auth.model';

const CLAVE_SESION = 'tqa.sesion';

/**
 * Sesion del TQA: un solo administrador y un JWT sin token de refresco.
 * Se guarda en localStorage para que sobreviva a un F5 (las claves llevan el
 * prefijo "tqa." para no mezclarse con las de PhishShield en localhost).
 * Cuando el JWT vence, el interceptor manda al login; las ejecuciones que
 * estaban corriendo siguen en qa-backend.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {

  private http = inject(HttpClient);
  private router = inject(Router);

  private readonly sesion = signal<SesionTqa | null>(leerSesionGuardada());

  readonly usuario = computed(() => this.sesion()?.usuario ?? null);
  readonly autenticado = computed(() => this.sesion() !== null);
  /** El usuario, si es un correo: sirve de destinatario por defecto de los reportes. */
  readonly correo = computed(() => {
    const usuario = this.usuario();
    return usuario && usuario.includes('@') ? usuario : null;
  });

  login(usuario: string, contrasena: string): Observable<string> {
    return this.http.post<LoginResponse>(`${API_URL}/auth/login`, { usuario: usuario.trim(), contrasena }).pipe(
      tap((respuesta) => this.guardar(respuesta)),
      map((respuesta) => respuesta.usuario));
  }

  /** No hay nada que revocar en el servidor (sin token de refresco): basta con olvidar el JWT. */
  logout(): void {
    this.limpiar();
    this.router.navigate(['/login']);
  }

  tokenAcceso(): string | null {
    return this.sesion()?.tokenAcceso ?? null;
  }

  limpiar(): void {
    localStorage.removeItem(CLAVE_SESION);
    this.sesion.set(null);
  }

  private guardar(respuesta: LoginResponse): void {
    const sesion: SesionTqa = { tokenAcceso: respuesta.tokenAcceso, venceEn: respuesta.venceEn, usuario: respuesta.usuario };
    localStorage.setItem(CLAVE_SESION, JSON.stringify(sesion));
    this.sesion.set(sesion);
  }
}

/** La sesion guardada, si existe y no vencio. */
function leerSesionGuardada(): SesionTqa | null {
  try {
    const texto = localStorage.getItem(CLAVE_SESION);
    if (!texto) {
      return null;
    }
    const sesion = JSON.parse(texto) as SesionTqa;
    if (!sesion.tokenAcceso || !sesion.usuario || new Date(sesion.venceEn).getTime() <= Date.now()) {
      localStorage.removeItem(CLAVE_SESION);
      return null;
    }
    return sesion;
  } catch {
    return null;
  }
}

import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { API_URL } from '../api';
import { AuthService } from './auth.service';

describe('AuthService', () => {

  function configurar(): { auth: AuthService; backend: HttpTestingController } {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([{ path: 'login', children: [] }])],
    });
    return { auth: TestBed.inject(AuthService), backend: TestBed.inject(HttpTestingController) };
  }

  beforeEach(() => localStorage.clear());
  afterEach(() => localStorage.clear());

  it('el login guarda la sesion y expone el usuario y su correo', () => {
    const { auth, backend } = configurar();
    const venceEn = new Date(Date.now() + 3600_000).toISOString();

    auth.login('  tqa@phishshield.bo ', 'secreta').subscribe();
    const peticion = backend.expectOne(`${API_URL}/auth/login`);
    expect(peticion.request.body).toEqual({ usuario: 'tqa@phishshield.bo', contrasena: 'secreta' });
    peticion.flush({ tokenAcceso: 'jwt', venceEn, usuario: 'tqa@phishshield.bo' });

    expect(auth.autenticado()).toBe(true);
    expect(auth.tokenAcceso()).toBe('jwt');
    expect(auth.correo()).toBe('tqa@phishshield.bo');
    expect(JSON.parse(localStorage.getItem('tqa.sesion')!).tokenAcceso).toBe('jwt');
  });

  it('si el usuario no es un correo, no hay correo por defecto', () => {
    localStorage.setItem('tqa.sesion', JSON.stringify(
      { tokenAcceso: 'jwt', usuario: 'admin', venceEn: new Date(Date.now() + 60_000).toISOString() }));
    const { auth } = configurar();

    expect(auth.usuario()).toBe('admin');
    expect(auth.correo()).toBeNull();
  });

  it('una sesion guardada que ya vencio se descarta al abrir la pagina', () => {
    localStorage.setItem('tqa.sesion', JSON.stringify(
      { tokenAcceso: 'jwt', usuario: 'tqa@phishshield.bo', venceEn: new Date(Date.now() - 1000).toISOString() }));
    const { auth } = configurar();

    expect(auth.autenticado()).toBe(false);
    expect(localStorage.getItem('tqa.sesion')).toBeNull();
  });

  it('logout borra la sesion sin llamar al servidor', () => {
    localStorage.setItem('tqa.sesion', JSON.stringify(
      { tokenAcceso: 'jwt', usuario: 'tqa@phishshield.bo', venceEn: new Date(Date.now() + 60_000).toISOString() }));
    const { auth, backend } = configurar();

    auth.logout();

    expect(auth.autenticado()).toBe(false);
    expect(localStorage.getItem('tqa.sesion')).toBeNull();
    backend.verify();
  });
});

import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { API_URL } from '../api';
import { authInterceptor } from './auth.interceptor';

describe('authInterceptor', () => {
  let http: HttpClient;
  let backend: HttpTestingController;

  function sesion(token: string): void {
    localStorage.setItem('tqa.sesion', JSON.stringify(
      { tokenAcceso: token, usuario: 'tqa@phishshield.bo', venceEn: new Date(Date.now() + 60_000).toISOString() }));
  }

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        provideRouter([{ path: 'login', children: [] }]),
      ],
    });
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    backend.verify();
    localStorage.clear();
  });

  it('agrega el token a las peticiones a qa-backend', () => {
    sesion('token-tqa');

    http.get(`${API_URL}/qa/casos`).subscribe();

    const peticion = backend.expectOne(`${API_URL}/qa/casos`);
    expect(peticion.request.headers.get('Authorization')).toBe('Bearer token-tqa');
    peticion.flush([]);
  });

  it('no manda el token al login ni a otros servidores', () => {
    sesion('token-tqa');

    http.post(`${API_URL}/auth/login`, {}).subscribe();
    http.get('http://localhost:8080/api/analisis').subscribe();

    expect(backend.expectOne(`${API_URL}/auth/login`).request.headers.has('Authorization')).toBe(false);
    expect(backend.expectOne('http://localhost:8080/api/analisis').request.headers.has('Authorization')).toBe(false);
  });

  it('un 401 borra la sesion y manda al login recordando la pagina', () => {
    sesion('token-vencido');
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate');
    let error: unknown;

    http.get(`${API_URL}/qa/casos`).subscribe({ error: (e) => (error = e) });
    backend.expectOne(`${API_URL}/qa/casos`).flush({ estado: 401 }, { status: 401, statusText: 'Unauthorized' });

    expect(error).toBeTruthy();
    expect(localStorage.getItem('tqa.sesion')).toBeNull();
    expect(navegar).toHaveBeenCalledWith(['/login'], expect.objectContaining({ queryParams: expect.anything() }));
  });

  it('otros errores pasan sin tocar la sesion', () => {
    sesion('token-tqa');

    http.post(`${API_URL}/qa/ejecuciones`, {}).subscribe({ error: () => undefined });
    backend.expectOne(`${API_URL}/qa/ejecuciones`).flush({ estado: 409 }, { status: 409, statusText: 'Conflict' });

    expect(localStorage.getItem('tqa.sesion')).not.toBeNull();
  });
});

import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { ActivatedRouteSnapshot, RouterStateSnapshot, UrlTree, provideRouter } from '@angular/router';
import { authGuard, invitadoGuard } from './auth.guard';

describe('guards de sesion', () => {

  function configurar(conSesion: boolean): void {
    localStorage.clear();
    if (conSesion) {
      localStorage.setItem('tqa.sesion', JSON.stringify(
        { tokenAcceso: 'jwt', usuario: 'tqa@phishshield.bo', venceEn: new Date(Date.now() + 60_000).toISOString() }));
    }
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])] });
  }

  const ejecutar = (guard: typeof authGuard, url = '/') =>
    TestBed.runInInjectionContext(() => guard({} as ActivatedRouteSnapshot, { url } as RouterStateSnapshot));

  afterEach(() => localStorage.clear());

  it('sin sesion, authGuard manda al login recordando la pagina', () => {
    configurar(false);
    const resultado = ejecutar(authGuard, '/?x=1') as UrlTree;

    expect(resultado.toString()).toBe('/login?volver=%2F%3Fx%3D1');
  });

  it('con sesion, authGuard deja pasar', () => {
    configurar(true);
    expect(ejecutar(authGuard)).toBe(true);
  });

  it('invitadoGuard saca del login a quien ya tiene sesion', () => {
    configurar(true);
    expect((ejecutar(invitadoGuard) as UrlTree).toString()).toBe('/');

    TestBed.resetTestingModule();
    configurar(false);
    expect(ejecutar(invitadoGuard)).toBe(true);
  });
});

import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { App } from './app';
import { routes } from './app.routes';
import { environment } from '../environments/environment';
import { API_URL } from './core/api';

describe('App', () => {

  async function configurar(): Promise<void> {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter(routes)],
    }).compileComponents();
  }

  beforeEach(() => localStorage.clear());
  afterEach(() => localStorage.clear());

  it('se crea', async () => {
    await configurar();
    expect(TestBed.createComponent(App).componentInstance).toBeTruthy();
  });

  it('la URL del API sale de environment.ts y apunta a qa-backend (8090)', () => {
    expect(API_URL).toBe(environment.apiUrl);
    expect(API_URL).toContain(':8090');
  });

  it('sin sesion, entrar a / lleva al login', async () => {
    await configurar();
    const harness = await RouterTestingHarness.create();

    await harness.navigateByUrl('/');

    expect(TestBed.inject(Router).url).toBe('/login?volver=%2F');
  });

  it('con sesion, / muestra el marco con la marca TQA y el usuario', async () => {
    localStorage.setItem('tqa.sesion', JSON.stringify(
      { tokenAcceso: 'jwt', usuario: 'tqa@phishshield.bo', venceEn: new Date(Date.now() + 60_000).toISOString() }));
    await configurar();
    const harness = await RouterTestingHarness.create();

    await harness.navigateByUrl('/');

    const texto = harness.routeNativeElement?.ownerDocument.body.textContent ?? '';
    expect(TestBed.inject(Router).url).toBe('/');
    expect(texto).toContain('TQA');
    expect(texto).toContain('tqa@phishshield.bo');
  });
});

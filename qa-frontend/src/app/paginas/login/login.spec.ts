import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { API_URL } from '../../core/api';
import { Login } from './login';

describe('Login', () => {
  let fixture: ComponentFixture<Login>;
  let http: HttpTestingController;

  const texto = () => (fixture.nativeElement as HTMLElement).textContent ?? '';

  beforeEach(async () => {
    localStorage.clear();
    await TestBed.configureTestingModule({
      imports: [Login],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(Login);
    fixture.detectChanges();
  });

  afterEach(() => {
    http.verify();
    localStorage.clear();
  });

  it('muestra la marca PhishShield TQA para que se note que es otro sistema', () => {
    expect(texto()).toContain('PhishShield');
    expect(texto()).toContain('TQA');
    expect(texto()).toContain('No es su cuenta de PhishShield');
  });

  it('sin datos no llama al servidor y avisa', () => {
    fixture.componentInstance.entrar();
    fixture.detectChanges();

    http.expectNone(`${API_URL}/auth/login`);
    expect(texto()).toContain('Escriba su usuario y su contraseña.');
  });

  it('con credenciales correctas guarda la sesion y entra al Centro de Pruebas', () => {
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
    fixture.componentInstance.usuario = 'tqa@phishshield.bo';
    fixture.componentInstance.contrasena = 'secreta';

    fixture.componentInstance.entrar();
    http.expectOne(`${API_URL}/auth/login`).flush(
      { tokenAcceso: 'jwt', venceEn: new Date(Date.now() + 60_000).toISOString(), usuario: 'tqa@phishshield.bo' });

    expect(localStorage.getItem('tqa.sesion')).not.toBeNull();
    expect(navegar).toHaveBeenCalledWith('/');
  });

  it('un 401 muestra el mensaje del servidor y vuelve a habilitar el formulario', () => {
    fixture.componentInstance.usuario = 'tqa@phishshield.bo';
    fixture.componentInstance.contrasena = 'mala';

    fixture.componentInstance.entrar();
    http.expectOne(`${API_URL}/auth/login`).flush(
      { estado: 401, mensaje: 'Usuario o contraseña incorrectos' }, { status: 401, statusText: 'Unauthorized' });
    fixture.detectChanges();

    expect(texto()).toContain('Usuario o contraseña incorrectos');
    expect(fixture.componentInstance.enviando()).toBe(false);
  });
});

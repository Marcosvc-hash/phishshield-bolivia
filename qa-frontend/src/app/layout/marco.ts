import { Component, inject } from '@angular/core';
import { RouterLink, RouterOutlet } from '@angular/router';
import { AuthService } from '../core/auth/auth.service';
import { Icono } from '../core/ui/icono';
import { Marca } from '../core/ui/marca';

/**
 * Marco de las paginas con sesion: barra superior con la marca TQA, el
 * usuario y "Cerrar sesion". El TQA tiene una sola pantalla, asi que no hay
 * menu lateral como en PhishShield.
 */
@Component({
  selector: 'app-marco',
  imports: [RouterOutlet, RouterLink, Icono, Marca],
  template: `
    <a class="saltar-contenido" href="#contenido">Saltar al contenido</a>
    <header class="barra">
      <a routerLink="/" class="enlace-marca" aria-label="PhishShield TQA, ir al Centro de Pruebas"><app-marca [claro]="true" [compacta]="true" /></a>
      <span class="titulo">Centro de Pruebas</span>
      @if (auth.usuario(); as usuario) {
        <span class="quien" title="Administrador del TQA">
          <app-icono nombre="usuario" [tamano]="16" /> <span class="usuario">{{ usuario }}</span>
        </span>
        <button type="button" class="btn btn-secundario btn-sm salir" (click)="auth.logout()">
          <app-icono nombre="salir" [tamano]="16" /> Cerrar sesión
        </button>
      }
    </header>
    <main id="contenido" class="contenido" tabindex="-1">
      <router-outlet />
    </main>
  `,
  styles: `
    .barra {
      position: sticky; top: 0; z-index: 30; display: flex; align-items: center; gap: 16px;
      height: 64px; padding: 0 32px; background: linear-gradient(90deg, #0b2e2b, #0f1f3d); color: #e2f5f2;
    }
    .enlace-marca { text-decoration: none; border-radius: var(--radio-sm); }
    .barra :focus-visible { outline-color: #5eead4; }
    .titulo { flex: 1; min-width: 0; font-size: var(--t-md); font-weight: 600; color: #99c9c2; }
    .quien { display: inline-flex; align-items: center; gap: 6px; font-size: var(--t-sm); min-width: 0; }
    .usuario { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
    .contenido { display: block; padding: 28px 32px 48px; width: 100%; max-width: 1440px; margin: 0 auto; }
    .contenido:focus { outline: none; }
    @media (max-width: 760px) {
      .barra { padding: 0 12px; gap: 10px; }
      .titulo, .quien { display: none; }
      .salir { margin-left: auto; }
      .contenido { padding: 20px 16px 40px; }
    }
  `
})
export class Marco {
  protected auth = inject(AuthService);
}

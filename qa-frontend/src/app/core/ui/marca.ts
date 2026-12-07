import { Component, input } from '@angular/core';
import { Icono } from './icono';

/**
 * Logotipo de PhishShield TQA: el mismo escudo de PhishShield, pero en un
 * sello verde azulado y con "TQA", para que se note que es un sistema aparte.
 * "claro" es para fondos oscuros (barra superior, panel de login).
 */
@Component({
  selector: 'app-marca',
  imports: [Icono],
  template: `
    <span class="marca" [class.claro]="claro()">
      <span class="sello"><app-icono nombre="escudo-check" [tamano]="compacta() ? 18 : 20" /></span>
      <span class="nombre">PhishShield<span class="sistema">TQA · Centro de Pruebas</span></span>
    </span>
  `,
  styles: `
    .marca { display: inline-flex; align-items: center; gap: 10px; color: var(--texto); }
    .sello {
      display: grid; place-items: center; width: 34px; height: 34px; border-radius: 9px;
      background: linear-gradient(135deg, #0d9488, #134e4a); color: #fff;
      box-shadow: 0 2px 6px rgba(13, 148, 136, 0.35);
    }
    .nombre { display: flex; flex-direction: column; font-weight: 700; font-size: 1.05rem; letter-spacing: -0.02em; line-height: 1.1; }
    .sistema { font-size: 0.68rem; font-weight: 600; letter-spacing: 0.12em; text-transform: uppercase; color: #0f766e; }
    .claro { color: #fff; }
    .claro .sistema { color: #5eead4; }
  `
})
export class Marca {
  readonly claro = input(false);
  readonly compacta = input(false);
}

import { Component } from '@angular/core';
import { Icono } from '../../core/ui/icono';
import { Marca } from '../../core/ui/marca';

/**
 * Mitad izquierda del login: la marca TQA y que hace el sistema.
 * En celular se reduce a una franja con el logotipo.
 */
@Component({
  selector: 'app-panel-marca',
  imports: [Icono, Marca],
  template: `
    <aside class="panel">
      <app-marca [claro]="true" />

      <div class="mensaje">
        <h2>Pruebe PhishShield desde afuera</h2>
        <p>Un sistema aparte que ejecuta los casos de prueba contra PhishShield por su API y su interfaz, y guarda la evidencia de cada ejecución.</p>
        <ul>
          <li><app-icono nombre="enlace" [tamano]="18" /> API con Rest Assured, interfaz con Playwright</li>
          <li><app-icono nombre="actividad" [tamano]="18" /> Carga, estrés y robustez del modelo de IA</li>
          <li><app-icono nombre="registro" [tamano]="18" /> Reportes PDF y HTML de cada ejecución</li>
        </ul>
      </div>

      <p class="pie">Solo contra una instalación de pruebas (phishshield_qa)</p>
    </aside>
  `,
  styles: `
    :host { display: contents; }
    .panel {
      position: relative; overflow: hidden; display: flex; flex-direction: column; justify-content: space-between;
      gap: 32px; padding: 40px 48px; color: #ccfbf1;
      background:
        radial-gradient(circle at 85% 15%, rgba(45, 212, 191, 0.28), transparent 45%),
        radial-gradient(circle at 10% 90%, rgba(30, 64, 175, 0.35), transparent 45%),
        linear-gradient(160deg, #0b2e2b 0%, #0f1f3d 100%);
    }
    .panel::after {
      content: ""; position: absolute; inset: 0; pointer-events: none; opacity: 0.05;
      background-image: linear-gradient(#fff 1px, transparent 1px), linear-gradient(90deg, #fff 1px, transparent 1px);
      background-size: 32px 32px;
    }
    app-marca, .mensaje, .pie { position: relative; z-index: 1; }
    .mensaje { max-width: 440px; }
    h2 { color: #fff; font-size: 2rem; font-weight: 700; letter-spacing: -0.03em; line-height: 1.15; }
    p { margin-top: 12px; font-size: var(--t-md); line-height: 1.6; }
    ul { display: flex; flex-direction: column; gap: 14px; margin: 32px 0 0; padding: 0; list-style: none; }
    li { display: flex; align-items: center; gap: 12px; color: #fff; font-weight: 500; }
    li app-icono {
      display: grid; place-items: center; width: 34px; height: 34px; border-radius: 8px;
      background: rgba(255, 255, 255, 0.1); color: #5eead4;
    }
    .pie { font-size: var(--t-sm); color: #99c9c2; }
    @media (max-width: 900px) {
      .panel { padding: 16px 20px; }
      .mensaje, .pie { display: none; }
    }
  `
})
export class PanelMarca {
}

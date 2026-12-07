import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { mensajeDeError } from '../../core/errores';
import { Icono } from '../../core/ui/icono';
import { PanelMarca } from './panel-marca';

/** Login del TQA con el administrador de qa-backend (QA_ADMIN_USUARIO). */
@Component({
  selector: 'app-login',
  imports: [FormsModule, Icono, PanelMarca],
  templateUrl: './login.html',
  styleUrl: './login.css'
})
export class Login {

  private auth = inject(AuthService);
  private router = inject(Router);
  private ruta = inject(ActivatedRoute);

  usuario = '';
  contrasena = '';
  enviando = signal(false);
  error = signal<string | null>(null);
  mostrarContrasena = signal(false);

  /** Un campo muestra su error cuando la persona ya paso por el o intento enviar. */
  protected tocado = { usuario: false, contrasena: false };
  protected intentoEnviar = false;

  protected errorUsuario(): string | null {
    return (this.tocado.usuario || this.intentoEnviar) && !this.usuario.trim() ? 'Escriba su usuario.' : null;
  }

  protected errorContrasena(): string | null {
    return (this.tocado.contrasena || this.intentoEnviar) && !this.contrasena ? 'Escriba su contraseña.' : null;
  }

  entrar(): void {
    this.intentoEnviar = true;
    if (!this.usuario.trim() || !this.contrasena) {
      this.error.set('Escriba su usuario y su contraseña.');
      return;
    }
    this.enviando.set(true);
    this.error.set(null);

    this.auth.login(this.usuario, this.contrasena).subscribe({
      next: () => {
        // Si el guard lo mando aca desde una pagina protegida, vuelve a ella
        const volver = this.ruta.snapshot.queryParamMap.get('volver');
        this.router.navigateByUrl(volver && volver.startsWith('/') && !volver.startsWith('/login') ? volver : '/');
      },
      error: (err) => {
        this.error.set(mensajeDeError(err, 'No se pudo iniciar sesión.'));
        this.enviando.set(false);
      }
    });
  }
}

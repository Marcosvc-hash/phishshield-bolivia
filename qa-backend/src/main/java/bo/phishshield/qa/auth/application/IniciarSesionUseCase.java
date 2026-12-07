package bo.phishshield.qa.auth.application;

import bo.phishshield.qa.auth.domain.model.Administrador;
import bo.phishshield.qa.auth.domain.model.CredencialesInvalidasException;
import bo.phishshield.qa.auth.domain.model.TokenAcceso;
import bo.phishshield.qa.auth.domain.port.out.AdministradorPort;
import bo.phishshield.qa.auth.domain.port.out.TokenAccesoPort;
import bo.phishshield.qa.auth.domain.port.out.VerificadorContrasenaPort;

import java.util.Optional;

/**
 * Caso de uso: iniciar sesion en el TQA con el administrador de las
 * variables de entorno. Devuelve un JWT; no hay token de refresco.
 *
 * Si el usuario no existe, igual se compara la contrasena con un hash de
 * relleno: asi la respuesta tarda lo mismo y no revela que usuarios existen.
 */
public class IniciarSesionUseCase {

    /** Hash BCrypt (costo 10) de un texto al azar: solo sirve para gastar el mismo tiempo. */
    static final String HASH_DE_RELLENO = "$2a$10$7EqJtq98hPqEX7fNZaFWoOhi5BWX4Z3kzj5bF0aYb5RkC2n8dOUbu";

    private final AdministradorPort administradores;
    private final VerificadorContrasenaPort verificador;
    private final TokenAccesoPort tokens;

    public IniciarSesionUseCase(AdministradorPort administradores, VerificadorContrasenaPort verificador,
                                TokenAccesoPort tokens) {
        this.administradores = administradores;
        this.verificador = verificador;
        this.tokens = tokens;
    }

    public TokenAcceso ejecutar(ComandoIniciarSesion comando) {
        String usuario = comando.usuario() == null ? "" : comando.usuario().strip();
        String contrasena = comando.contrasena() == null ? "" : comando.contrasena();

        Optional<Administrador> admin = usuario.isEmpty() ? Optional.empty()
                : administradores.buscarPorUsuario(usuario);
        boolean coincide = verificador.coincide(contrasena,
                admin.map(Administrador::hashContrasena).orElse(HASH_DE_RELLENO));

        if (admin.isEmpty() || !coincide || contrasena.isEmpty()) {
            throw new CredencialesInvalidasException();
        }
        return tokens.emitir(admin.get().usuario());
    }
}

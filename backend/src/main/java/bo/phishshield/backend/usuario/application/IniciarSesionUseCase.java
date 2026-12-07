package bo.phishshield.backend.usuario.application;

import bo.phishshield.backend.usuario.domain.model.CredencialesInvalidasException;
import bo.phishshield.backend.usuario.domain.model.CuentaBloqueadaException;
import bo.phishshield.backend.usuario.domain.model.CuentaNoHabilitadaException;
import bo.phishshield.backend.usuario.domain.model.EventoAcceso;
import bo.phishshield.backend.usuario.domain.model.SesionRefresco;
import bo.phishshield.backend.usuario.domain.model.TipoEventoAcceso;
import bo.phishshield.backend.usuario.domain.model.TokenRefresco;
import bo.phishshield.backend.usuario.domain.model.Usuario;
import bo.phishshield.backend.usuario.domain.port.out.PasswordHasherPort;
import bo.phishshield.backend.usuario.domain.port.out.RegistroAccesoPort;
import bo.phishshield.backend.usuario.domain.port.out.SesionRepositoryPort;
import bo.phishshield.backend.usuario.domain.port.out.TokenAccesoPort;
import bo.phishshield.backend.usuario.domain.port.out.UsuarioRepositoryPort;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * Caso de uso: iniciar sesion con email y contrasena.
 *
 * Cada intento, exitoso o fallido, queda en el registro de accesos.
 * No hay una transaccion que envuelva todo a proposito: cuando el login
 * falla, el intento registrado debe quedar guardado aunque se lance la excepcion.
 *
 * Bloqueo temporal (S3): 5 contrasenas incorrectas seguidas bloquean la cuenta
 * 15 minutos (ver Usuario). Mientras dure, ni siquiera se compara la
 * contrasena: asi un ataque de fuerza bruta no puede seguir probando.
 */
public class IniciarSesionUseCase {

    private final UsuarioRepositoryPort usuarioRepository;
    private final PasswordHasherPort passwordHasher;
    private final TokenAccesoPort tokenAcceso;
    private final SesionRepositoryPort sesionRepository;
    private final RegistroAccesoPort registroAcceso;
    private final Clock reloj;
    private final Duration duracionRefresco;

    /**
     * HASH_DE_RELLENO (N3): cuando el email no existe se compara la contrasena
     * contra este hash, que se descarta. Sin esto, la respuesta para un email
     * inexistente llegaba unos 70 ms antes (no se ejecutaba BCrypt) y midiendo
     * el tiempo se podia saber que emails estan registrados. Se calcula una
     * vez con el mismo hasher, asi tiene el mismo costo que los hashes reales.
     */
    private final String hashDeRelleno;

    public IniciarSesionUseCase(UsuarioRepositoryPort usuarioRepository,
                                PasswordHasherPort passwordHasher,
                                TokenAccesoPort tokenAcceso,
                                SesionRepositoryPort sesionRepository,
                                RegistroAccesoPort registroAcceso,
                                Clock reloj,
                                Duration duracionRefresco) {
        this.usuarioRepository = usuarioRepository;
        this.passwordHasher = passwordHasher;
        this.tokenAcceso = tokenAcceso;
        this.sesionRepository = sesionRepository;
        this.registroAcceso = registroAcceso;
        this.reloj = reloj;
        this.duracionRefresco = duracionRefresco;
        this.hashDeRelleno = passwordHasher.hashear("relleno-" + UUID.randomUUID());
    }

    public SesionIniciada ejecutar(ComandoIniciarSesion comando) {
        OffsetDateTime ahora = OffsetDateTime.now(reloj);
        Optional<Usuario> encontrado = usuarioRepository.buscarPorEmail(comando.email());

        if (encontrado.isEmpty()) {
            passwordHasher.coincide(comando.contrasena(), hashDeRelleno);   // mismo tiempo que un email real
            registrar(comando, TipoEventoAcceso.LOGIN_FALLIDO, null, "email_no_registrado");
            throw new CredencialesInvalidasException();
        }

        Usuario usuario = encontrado.get();

        if (usuario.estaBloqueado(ahora)) {
            registrar(comando, TipoEventoAcceso.LOGIN_FALLIDO, usuario.getId(), "cuenta_bloqueada_temporalmente");
            throw new CuentaBloqueadaException(usuario.getBloqueadoHasta());
        }

        if (!passwordHasher.coincide(comando.contrasena(), usuario.getPasswordHash())) {
            usuario.registrarLoginFallido(ahora);
            usuarioRepository.guardar(usuario);
            registrar(comando, TipoEventoAcceso.LOGIN_FALLIDO, usuario.getId(), "contrasena_incorrecta");
            // El intento que provoca el bloqueo ya lo avisa: la persona sabe que esperar
            if (usuario.estaBloqueado(ahora)) {
                throw new CuentaBloqueadaException(usuario.getBloqueadoHasta());
            }
            throw new CredencialesInvalidasException();
        }

        if (!usuario.puedeIniciarSesion()) {
            registrar(comando, TipoEventoAcceso.LOGIN_FALLIDO, usuario.getId(),
                    "cuenta_" + usuario.getEstado().aValorBd());
            throw new CuentaNoHabilitadaException(usuario.getEstado());
        }

        usuario.registrarLoginExitoso(ahora);
        usuarioRepository.guardar(usuario);

        String refresco = TokenRefresco.nuevo();
        OffsetDateTime refrescoExpira = ahora.plus(duracionRefresco);
        sesionRepository.guardar(SesionRefresco.nueva(
                usuario.getId(), TokenRefresco.hashDe(refresco), refrescoExpira, comando.userAgent()));

        registrar(comando, TipoEventoAcceso.LOGIN_EXITOSO, usuario.getId(), null);

        return new SesionIniciada(usuario, tokenAcceso.emitir(usuario), refresco, refrescoExpira);
    }

    private void registrar(ComandoIniciarSesion comando, TipoEventoAcceso tipo,
                           Long idUsuario, String motivo) {
        registroAcceso.registrar(new EventoAcceso(
                tipo, idUsuario, comando.email(), motivo, comando.ip(), comando.userAgent()));
    }
}

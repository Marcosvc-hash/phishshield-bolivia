package bo.phishshield.backend.usuario.application;

import bo.phishshield.backend.usuario.domain.model.SesionInvalidaException;
import bo.phishshield.backend.usuario.domain.model.SesionRefresco;
import bo.phishshield.backend.usuario.domain.model.TokenRefresco;
import bo.phishshield.backend.usuario.domain.model.Usuario;
import bo.phishshield.backend.usuario.domain.port.out.SesionRepositoryPort;
import bo.phishshield.backend.usuario.domain.port.out.TokenAccesoPort;
import bo.phishshield.backend.usuario.domain.port.out.UsuarioRepositoryPort;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;

/**
 * Caso de uso: cambiar un token de refresco por un token de acceso nuevo.
 *
 * El token de refresco se rota: el usado se revoca y se entrega otro.
 *
 * Deteccion de reuso (S5): un token de refresco solo sirve una vez. Si llega
 * uno que ya fue revocado, alguien lo esta reusando: o lo robaron, o el dueno
 * legitimo ya lo uso y quien lo presenta ahora es otro. Como no se puede saber
 * cual de los dos es el atacante, se revocan TODAS las sesiones del usuario y
 * los dos tienen que volver a iniciar sesion. Lo mismo si dos peticiones con
 * el mismo token llegan a la vez: la revocacion es atomica, solo una gana y la
 * otra se trata como reuso.
 */
public class RefrescarSesionUseCase {

    private static final System.Logger LOG = System.getLogger(RefrescarSesionUseCase.class.getName());

    private final UsuarioRepositoryPort usuarioRepository;
    private final TokenAccesoPort tokenAcceso;
    private final SesionRepositoryPort sesionRepository;
    private final Clock reloj;
    private final Duration duracionRefresco;

    public RefrescarSesionUseCase(UsuarioRepositoryPort usuarioRepository,
                                  TokenAccesoPort tokenAcceso,
                                  SesionRepositoryPort sesionRepository,
                                  Clock reloj,
                                  Duration duracionRefresco) {
        this.usuarioRepository = usuarioRepository;
        this.tokenAcceso = tokenAcceso;
        this.sesionRepository = sesionRepository;
        this.reloj = reloj;
        this.duracionRefresco = duracionRefresco;
    }

    public SesionIniciada ejecutar(String tokenRefresco) {
        if (tokenRefresco == null || tokenRefresco.isBlank()) {
            throw new SesionInvalidaException();
        }
        OffsetDateTime ahora = OffsetDateTime.now(reloj);

        SesionRefresco sesion = sesionRepository.buscarPorHash(TokenRefresco.hashDe(tokenRefresco))
                .orElseThrow(SesionInvalidaException::new);

        if (sesion.revocada()) {
            throw reusoDetectado(sesion.idUsuario(), "token de refresco ya revocado");
        }
        if (!sesion.vigente(ahora)) {
            throw new SesionInvalidaException();   // vencido: no es reuso, solo vencio
        }

        // Si desactivaron al usuario mientras tenia la sesion abierta, no se renueva
        Usuario usuario = usuarioRepository.buscarPorId(sesion.idUsuario())
                .filter(Usuario::puedeIniciarSesion)
                .orElseThrow(SesionInvalidaException::new);

        if (!sesionRepository.revocarSiVigente(sesion.id())) {
            // Otra peticion con el mismo token la revoco entre la lectura y este UPDATE
            throw reusoDetectado(usuario.getId(), "dos refrescos simultaneos con el mismo token");
        }

        String nuevo = TokenRefresco.nuevo();
        OffsetDateTime expira = ahora.plus(duracionRefresco);
        sesionRepository.guardar(SesionRefresco.nueva(
                usuario.getId(), TokenRefresco.hashDe(nuevo), expira, sesion.userAgent()));

        return new SesionIniciada(usuario, tokenAcceso.emitir(usuario), nuevo, expira);
    }

    /** Revoca todas las sesiones del usuario y devuelve la excepcion que corta el refresco. */
    private SesionInvalidaException reusoDetectado(Long idUsuario, String motivo) {
        int revocadas = sesionRepository.revocarTodasDe(idUsuario);
        // System.Logger es del JDK: la capa de aplicacion sigue sin depender de Spring
        LOG.log(System.Logger.Level.WARNING,
                "Reuso de token de refresco ({0}) del usuario {1}: se revocaron sus {2} sesiones abiertas",
                motivo, idUsuario, revocadas);
        return new SesionInvalidaException();
    }
}

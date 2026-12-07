package bo.phishshield.backend.usuario.application;

import bo.phishshield.backend.shared.domain.model.Rol;
import bo.phishshield.backend.usuario.domain.model.EstadoUsuario;
import bo.phishshield.backend.usuario.domain.model.SesionInvalidaException;
import bo.phishshield.backend.usuario.domain.model.SesionRefresco;
import bo.phishshield.backend.usuario.domain.model.TokenAcceso;
import bo.phishshield.backend.usuario.domain.model.TokenRefresco;
import bo.phishshield.backend.usuario.domain.model.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Rotacion del token de refresco y deteccion de reuso (S5). */
class RefrescarSesionUseCaseTest {

    private static final Instant AHORA = Instant.parse("2026-12-07T15:00:00Z");
    private static final OffsetDateTime EN_7_DIAS = OffsetDateTime.ofInstant(AHORA, ZoneOffset.UTC).plusDays(7);
    private static final long ID_USUARIO = 1L;

    private final IniciarSesionUseCaseTest.UsuariosEnMemoria usuarios = new IniciarSesionUseCaseTest.UsuariosEnMemoria();
    private final IniciarSesionUseCaseTest.SesionesEnMemoria sesiones = new IniciarSesionUseCaseTest.SesionesEnMemoria();

    private final RefrescarSesionUseCase casoDeUso = new RefrescarSesionUseCase(
            usuarios,
            u -> new TokenAcceso("jwt-de-" + u.getEmail(), OffsetDateTime.ofInstant(AHORA, ZoneOffset.UTC)),
            sesiones,
            Clock.fixed(AHORA, ZoneOffset.UTC),
            Duration.ofDays(7));

    @BeforeEach
    void usuarioActivo() {
        usuarios.usuarios.add(new Usuario(ID_USUARIO, UUID.randomUUID(), null, "Carlos", "Mamani",
                "carlos@andina.bo", "hash:x", Rol.USUARIO, EstadoUsuario.ACTIVO, true, 0, null, null));
    }

    /** Abre una sesion para el usuario y devuelve el token de refresco en claro. */
    private String sesionAbierta() {
        String token = TokenRefresco.nuevo();
        sesiones.guardar(SesionRefresco.nueva(ID_USUARIO, TokenRefresco.hashDe(token), EN_7_DIAS, "JUnit"));
        return token;
    }

    private long abiertas() {
        return sesiones.sesiones.stream().filter(s -> !s.revocada()).count();
    }

    @Test
    void rota_el_token_revoca_el_usado_y_entrega_uno_nuevo() {
        String token = sesionAbierta();

        SesionIniciada nueva = casoDeUso.ejecutar(token);

        assertNotEquals(token, nueva.tokenRefresco());
        assertTrue(sesiones.buscarPorHash(TokenRefresco.hashDe(token)).orElseThrow().revocada());
        assertFalse(sesiones.buscarPorHash(TokenRefresco.hashDe(nueva.tokenRefresco())).orElseThrow().revocada());
        assertEquals(1, abiertas());
    }

    @Test
    void reusar_un_token_ya_rotado_revoca_todas_las_sesiones_del_usuario() {
        String robado = sesionAbierta();
        String otroDispositivo = sesionAbierta();
        SesionIniciada delDueno = casoDeUso.ejecutar(robado);   // el dueno lo usa primero
        assertEquals(2, abiertas());

        // El atacante presenta el token viejo
        assertThrows(SesionInvalidaException.class, () -> casoDeUso.ejecutar(robado));

        assertEquals(0, abiertas(), "Debio revocar todas las sesiones del usuario");
        assertThrows(SesionInvalidaException.class, () -> casoDeUso.ejecutar(delDueno.tokenRefresco()));
        assertThrows(SesionInvalidaException.class, () -> casoDeUso.ejecutar(otroDispositivo));
    }

    @Test
    void si_otra_peticion_gano_la_revocacion_se_trata_como_reuso() {
        String token = sesionAbierta();
        sesionAbierta();
        // Simula la carrera: entre la lectura y el UPDATE, otra peticion ya la revoco
        IniciarSesionUseCaseTest.SesionesEnMemoria conCarrera = new IniciarSesionUseCaseTest.SesionesEnMemoria() {
            @Override
            public boolean revocarSiVigente(Long idSesion) {
                super.revocarSiVigente(idSesion);
                return false;
            }
        };
        sesiones.sesiones.forEach(conCarrera.sesiones::add);
        RefrescarSesionUseCase enCarrera = new RefrescarSesionUseCase(usuarios,
                u -> new TokenAcceso("jwt", OffsetDateTime.ofInstant(AHORA, ZoneOffset.UTC)),
                conCarrera, Clock.fixed(AHORA, ZoneOffset.UTC), Duration.ofDays(7));

        assertThrows(SesionInvalidaException.class, () -> enCarrera.ejecutar(token));

        assertTrue(conCarrera.sesiones.stream().allMatch(SesionRefresco::revocada));
        assertEquals(2, conCarrera.sesiones.size(), "No debio emitir una sesion nueva");
    }

    @Test
    void un_token_vencido_no_es_reuso_y_no_revoca_las_demas() {
        String vencido = TokenRefresco.nuevo();
        sesiones.guardar(SesionRefresco.nueva(ID_USUARIO, TokenRefresco.hashDe(vencido),
                OffsetDateTime.ofInstant(AHORA, ZoneOffset.UTC).minusSeconds(1), "JUnit"));
        sesionAbierta();

        assertThrows(SesionInvalidaException.class, () -> casoDeUso.ejecutar(vencido));

        assertEquals(2, abiertas());
    }

    @Test
    void un_token_desconocido_es_invalido() {
        assertThrows(SesionInvalidaException.class, () -> casoDeUso.ejecutar("no-existe"));
        assertThrows(SesionInvalidaException.class, () -> casoDeUso.ejecutar(" "));
    }
}

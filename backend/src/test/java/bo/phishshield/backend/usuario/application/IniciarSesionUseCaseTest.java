package bo.phishshield.backend.usuario.application;

import bo.phishshield.backend.shared.domain.model.Rol;
import bo.phishshield.backend.usuario.domain.model.CredencialesInvalidasException;
import bo.phishshield.backend.usuario.domain.model.CuentaBloqueadaException;
import bo.phishshield.backend.usuario.domain.model.CuentaNoHabilitadaException;
import bo.phishshield.backend.usuario.domain.model.EstadoUsuario;
import bo.phishshield.backend.usuario.domain.model.EventoAcceso;
import bo.phishshield.backend.usuario.domain.model.SesionRefresco;
import bo.phishshield.backend.usuario.domain.model.TipoEventoAcceso;
import bo.phishshield.backend.usuario.domain.model.TokenAcceso;
import bo.phishshield.backend.usuario.domain.model.TokenRefresco;
import bo.phishshield.backend.usuario.domain.model.Usuario;
import bo.phishshield.backend.usuario.domain.port.out.PasswordHasherPort;
import bo.phishshield.backend.usuario.domain.port.out.SesionRepositoryPort;
import bo.phishshield.backend.usuario.domain.port.out.UsuarioRepositoryPort;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class IniciarSesionUseCaseTest {

    // ---- Dobles de prueba en memoria ----

    static class UsuariosEnMemoria implements UsuarioRepositoryPort {
        final List<Usuario> usuarios = new ArrayList<>();

        @Override public List<Usuario> listarTodos() { return List.copyOf(usuarios); }
        @Override public Optional<Usuario> buscarPorId(Long id) {
            return usuarios.stream().filter(u -> id.equals(u.getId())).findFirst();
        }
        @Override public Optional<Usuario> buscarPorUuid(UUID uuid) {
            return usuarios.stream().filter(u -> uuid.equals(u.getUuidPublico())).findFirst();
        }
        @Override public Optional<Usuario> buscarPorEmail(String email) {
            return usuarios.stream().filter(u -> email.equals(u.getEmail())).findFirst();
        }
        @Override public List<Usuario> listarPorEmpresa(Long idEmpresa) { return List.of(); }
        @Override public Usuario guardar(Usuario usuario) { return usuario; }
        @Override public boolean existeEmail(String email) { return buscarPorEmail(email).isPresent(); }
    }

    /** "Hashea" anteponiendo un prefijo: basta para probar la logica sin BCrypt. Cuenta las comparaciones. */
    static class HasherFalso implements PasswordHasherPort {
        final List<String> comparadosContra = new ArrayList<>();

        @Override public String hashear(String plana) { return "hash:" + plana; }
        @Override public boolean coincide(String plana, String hash) {
            comparadosContra.add(hash);
            return hash.equals("hash:" + plana);
        }
    }

    /** Las sesiones son records: revocar reemplaza la fila, como un UPDATE. */
    static class SesionesEnMemoria implements SesionRepositoryPort {
        final List<SesionRefresco> sesiones = new ArrayList<>();
        private long siguienteId = 1;

        @Override public SesionRefresco guardar(SesionRefresco s) {
            SesionRefresco conId = new SesionRefresco(siguienteId++, s.idUsuario(), s.hashToken(),
                    s.expiraEn(), s.revocada(), s.userAgent());
            sesiones.add(conId);
            return conId;
        }
        @Override public Optional<SesionRefresco> buscarPorHash(String hash) {
            return sesiones.stream().filter(s -> s.hashToken().equals(hash)).findFirst();
        }
        @Override public boolean revocarSiVigente(Long idSesion) {
            for (int i = 0; i < sesiones.size(); i++) {
                SesionRefresco s = sesiones.get(i);
                if (s.id().equals(idSesion) && !s.revocada()) {
                    sesiones.set(i, revocada(s));
                    return true;
                }
            }
            return false;
        }
        @Override public int revocarTodasDe(Long idUsuario) {
            int n = 0;
            for (int i = 0; i < sesiones.size(); i++) {
                SesionRefresco s = sesiones.get(i);
                if (s.idUsuario().equals(idUsuario) && !s.revocada()) {
                    sesiones.set(i, revocada(s));
                    n++;
                }
            }
            return n;
        }
        private static SesionRefresco revocada(SesionRefresco s) {
            return new SesionRefresco(s.id(), s.idUsuario(), s.hashToken(), s.expiraEn(), true, s.userAgent());
        }
    }

    private static final Instant AHORA = Instant.parse("2026-11-09T15:00:00Z");

    private final UsuariosEnMemoria usuarios = new UsuariosEnMemoria();
    private final SesionesEnMemoria sesiones = new SesionesEnMemoria();
    private final List<EventoAcceso> accesos = new ArrayList<>();
    private final HasherFalso hasher = new HasherFalso();

    private IniciarSesionUseCase casoDeUsoEn(Instant momento) {
        return new IniciarSesionUseCase(
                usuarios,
                hasher,
                u -> new TokenAcceso("jwt-de-" + u.getEmail(), OffsetDateTime.ofInstant(momento, ZoneOffset.UTC)),
                sesiones,
                accesos::add,
                Clock.fixed(momento, ZoneOffset.UTC),
                Duration.ofDays(7));
    }

    private final IniciarSesionUseCase casoDeUso = casoDeUsoEn(AHORA);

    private Usuario agregarUsuario(String email, String contrasena, EstadoUsuario estado) {
        Usuario usuario = new Usuario(1L, UUID.randomUUID(), null, "Carlos", "Mamani",
                email, "hash:" + contrasena, Rol.USUARIO, estado, true, 0, null, null);
        usuarios.usuarios.add(usuario);
        return usuario;
    }

    private SesionIniciada login(String email, String contrasena) {
        return casoDeUso.ejecutar(new ComandoIniciarSesion(email, contrasena, "127.0.0.1", "JUnit"));
    }

    // ---- Pruebas ----

    @Test
    void login_correcto_entrega_tokens_y_registra_el_acceso() {
        Usuario usuario = agregarUsuario("carlos@andina.bo", "clave-segura-1", EstadoUsuario.ACTIVO);

        // El email se normaliza: mayusculas y espacios no impiden entrar
        SesionIniciada sesion = login("  Carlos@Andina.BO ", "clave-segura-1");

        assertEquals("jwt-de-carlos@andina.bo", sesion.tokenAcceso().valor());
        assertNotNull(sesion.tokenRefresco());
        assertEquals(OffsetDateTime.ofInstant(AHORA, ZoneOffset.UTC).plusDays(7), sesion.refrescoExpiraEn());

        // En la base queda el hash del token de refresco, nunca el valor
        assertEquals(1, sesiones.sesiones.size());
        assertEquals(TokenRefresco.hashDe(sesion.tokenRefresco()), sesiones.sesiones.get(0).hashToken());

        assertEquals(TipoEventoAcceso.LOGIN_EXITOSO, accesos.get(0).tipo());
        assertNotNull(usuario.getUltimoLogin());
    }

    @Test
    void contrasena_incorrecta_lanza_credenciales_invalidas_y_registra_el_intento() {
        Usuario usuario = agregarUsuario("carlos@andina.bo", "clave-segura-1", EstadoUsuario.ACTIVO);

        assertThrows(CredencialesInvalidasException.class,
                () -> login("carlos@andina.bo", "otra-clave"));

        assertEquals(1, usuario.getIntentosFallidos());
        assertTrue(sesiones.sesiones.isEmpty());
        assertEquals(TipoEventoAcceso.LOGIN_FALLIDO, accesos.get(0).tipo());
        assertEquals("contrasena_incorrecta", accesos.get(0).motivo());
    }

    @Test
    void email_no_registrado_da_el_mismo_error_que_una_contrasena_incorrecta() {
        CredencialesInvalidasException ex = assertThrows(CredencialesInvalidasException.class,
                () -> login("nadie@andina.bo", "lo-que-sea"));

        assertEquals("Email o contraseña incorrectos", ex.getMessage());
        assertNull(accesos.get(0).idUsuario());
        assertEquals("email_no_registrado", accesos.get(0).motivo());
    }

    @Test
    void una_cuenta_inactiva_no_puede_entrar_aunque_la_contrasena_sea_correcta() {
        agregarUsuario("carlos@andina.bo", "clave-segura-1", EstadoUsuario.INACTIVO);

        assertThrows(CuentaNoHabilitadaException.class,
                () -> login("carlos@andina.bo", "clave-segura-1"));

        assertTrue(sesiones.sesiones.isEmpty());
        assertEquals("cuenta_inactivo", accesos.get(0).motivo());
    }

    // ---- Bloqueo temporal (S3) ----

    @Test
    void cuatro_intentos_fallidos_todavia_no_bloquean() {
        Usuario usuario = agregarUsuario("carlos@andina.bo", "clave-segura-1", EstadoUsuario.ACTIVO);

        for (int i = 0; i < 4; i++) {
            assertThrows(CredencialesInvalidasException.class, () -> login("carlos@andina.bo", "mala"));
        }

        assertEquals(4, usuario.getIntentosFallidos());
        assertNull(usuario.getBloqueadoHasta());
        login("carlos@andina.bo", "clave-segura-1");   // sigue pudiendo entrar
    }

    @Test
    void el_quinto_intento_fallido_bloquea_15_minutos_y_lo_avisa() {
        Usuario usuario = agregarUsuario("carlos@andina.bo", "clave-segura-1", EstadoUsuario.ACTIVO);
        for (int i = 0; i < 4; i++) {
            assertThrows(CredencialesInvalidasException.class, () -> login("carlos@andina.bo", "mala"));
        }

        CuentaBloqueadaException ex = assertThrows(CuentaBloqueadaException.class,
                () -> login("carlos@andina.bo", "mala"));

        OffsetDateTime hasta = OffsetDateTime.ofInstant(AHORA, ZoneOffset.UTC).plusMinutes(15);
        assertEquals(hasta, usuario.getBloqueadoHasta());
        assertEquals(hasta, ex.getHasta());
        assertTrue(ex.getMessage().contains("15 minutos"), ex.getMessage());
        assertTrue(ex.getMessage().contains("11:15"), ex.getMessage());   // 15:15 UTC = 11:15 en Bolivia
    }

    @Test
    void bloqueada_ni_la_contrasena_correcta_entra_ni_se_compara() {
        agregarUsuario("carlos@andina.bo", "clave-segura-1", EstadoUsuario.ACTIVO);
        for (int i = 0; i < 5; i++) {
            assertThrows(RuntimeException.class, () -> login("carlos@andina.bo", "mala"));
        }
        int comparacionesAntes = hasher.comparadosContra.size();

        assertThrows(CuentaBloqueadaException.class, () -> login("carlos@andina.bo", "clave-segura-1"));

        assertEquals(comparacionesAntes, hasher.comparadosContra.size(), "No debio comparar la contraseña");
        assertTrue(sesiones.sesiones.isEmpty());
        assertEquals("cuenta_bloqueada_temporalmente", accesos.getLast().motivo());
    }

    @Test
    void pasados_15_minutos_puede_entrar_y_el_bloqueo_se_limpia() {
        Usuario usuario = agregarUsuario("carlos@andina.bo", "clave-segura-1", EstadoUsuario.ACTIVO);
        for (int i = 0; i < 5; i++) {
            assertThrows(RuntimeException.class, () -> login("carlos@andina.bo", "mala"));
        }

        IniciarSesionUseCase despues = casoDeUsoEn(AHORA.plus(Duration.ofMinutes(15)));
        despues.ejecutar(new ComandoIniciarSesion("carlos@andina.bo", "clave-segura-1", "127.0.0.1", "JUnit"));

        assertNull(usuario.getBloqueadoHasta());
        assertEquals(0, usuario.getIntentosFallidos());
    }

    @Test
    void un_login_correcto_reinicia_el_contador() {
        Usuario usuario = agregarUsuario("carlos@andina.bo", "clave-segura-1", EstadoUsuario.ACTIVO);
        for (int i = 0; i < 4; i++) {
            assertThrows(CredencialesInvalidasException.class, () -> login("carlos@andina.bo", "mala"));
        }
        login("carlos@andina.bo", "clave-segura-1");
        assertThrows(CredencialesInvalidasException.class, () -> login("carlos@andina.bo", "mala"));

        assertEquals(1, usuario.getIntentosFallidos());
        assertNull(usuario.getBloqueadoHasta());
    }

    // ---- BCrypt de relleno (N3) ----

    @Test
    void con_un_email_inexistente_igual_compara_contra_el_hash_de_relleno() {
        assertThrows(CredencialesInvalidasException.class, () -> login("nadie@andina.bo", "lo-que-sea"));

        assertEquals(1, hasher.comparadosContra.size(), "Debio ejecutar una comparación, como con un email real");
        assertTrue(hasher.comparadosContra.get(0).startsWith("hash:relleno-"));
    }
}

package bo.phishshield.qa.auth.application;

import bo.phishshield.qa.auth.domain.model.Administrador;
import bo.phishshield.qa.auth.domain.model.CredencialesInvalidasException;
import bo.phishshield.qa.auth.domain.model.TokenAcceso;
import bo.phishshield.qa.auth.domain.port.out.TokenAccesoPort;
import bo.phishshield.qa.auth.domain.port.out.VerificadorContrasenaPort;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/** Login del TQA con dobles en memoria, sin Spring ni BCrypt real. */
class IniciarSesionUseCaseTest {

    /** "Hash" de mentira: el verificador falso compara "hash:" + contrasena. */
    private static final Administrador ADMIN = new Administrador("tqa@phishshield.bo", "hash:Correcta123");

    private final List<String> hashesComparados = new ArrayList<>();
    private final List<String> tokensEmitidos = new ArrayList<>();

    private final VerificadorContrasenaPort verificador = (plana, hash) -> {
        hashesComparados.add(hash);
        return hash.equals("hash:" + plana);
    };
    private final TokenAccesoPort tokens = usuario -> {
        tokensEmitidos.add(usuario);
        return new TokenAcceso("jwt-de-" + usuario, OffsetDateTime.now().plusHours(2));
    };

    private final IniciarSesionUseCase casoDeUso = new IniciarSesionUseCase(
            usuario -> usuario.equalsIgnoreCase(ADMIN.usuario()) ? Optional.of(ADMIN) : Optional.empty(),
            verificador, tokens);

    @Test
    void con_usuario_y_contrasena_correctos_emite_el_token() {
        TokenAcceso token = casoDeUso.ejecutar(new ComandoIniciarSesion(" TQA@phishshield.bo ", "Correcta123"));

        assertEquals("jwt-de-tqa@phishshield.bo", token.valor());
        assertEquals(List.of("tqa@phishshield.bo"), tokensEmitidos, "A nombre del usuario configurado");
    }

    @Test
    void una_contrasena_incorrecta_se_rechaza() {
        assertThrows(CredencialesInvalidasException.class,
                () -> casoDeUso.ejecutar(new ComandoIniciarSesion("tqa@phishshield.bo", "Otra")));
        assertTrue(tokensEmitidos.isEmpty());
    }

    @Test
    void un_usuario_inexistente_tambien_compara_contra_un_hash_para_tardar_lo_mismo() {
        CredencialesInvalidasException ex = assertThrows(CredencialesInvalidasException.class,
                () -> casoDeUso.ejecutar(new ComandoIniciarSesion("otro@phishshield.bo", "Correcta123")));

        assertEquals(List.of(IniciarSesionUseCase.HASH_DE_RELLENO), hashesComparados);
        assertEquals("Usuario o contraseña incorrectos", ex.getMessage(), "Mismo mensaje: no revela si existe");
    }

    @Test
    void datos_vacios_se_rechazan() {
        assertThrows(CredencialesInvalidasException.class,
                () -> casoDeUso.ejecutar(new ComandoIniciarSesion(null, null)));
        assertThrows(CredencialesInvalidasException.class,
                () -> casoDeUso.ejecutar(new ComandoIniciarSesion("tqa@phishshield.bo", "")));
        assertTrue(tokensEmitidos.isEmpty());
    }

    @Test
    void ni_el_comando_ni_el_administrador_imprimen_secretos() {
        assertFalse(new ComandoIniciarSesion("u", "Secreta").toString().contains("Secreta"));
        assertFalse(ADMIN.toString().contains("Correcta123"));
    }
}

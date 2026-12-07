package bo.phishshield.backend.analisis.infrastructure.web;

import bo.phishshield.backend.analisis.domain.model.Analisis;
import bo.phishshield.backend.analisis.domain.model.Indicador;
import bo.phishshield.backend.analisis.domain.model.OrigenAnalisis;
import bo.phishshield.backend.analisis.domain.model.UrlAnalizada;
import bo.phishshield.backend.analisis.infrastructure.web.dto.AnalisisResponse;
import bo.phishshield.backend.shared.domain.model.Rol;
import bo.phishshield.backend.shared.domain.model.UsuarioActual;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** N4: GET /api/analisis/{id} muestra la URL completa solo al dueno y al ADMIN. */
class UrlCompletaSoloParaElDuenoTest {

    private static final String URL = "https://banco-falso.xyz/login?token=abc123&correo=ana@x.bo";

    private static Analisis analisisDe(Long idUsuario) {
        Analisis a = Analisis.deUrl(UrlAnalizada.de(URL), OrigenAnalisis.WEB,
                List.of(new Indicador("URL_TLD_SOSPECHOSO", ".xyz", new BigDecimal("12"))));
        a.asignarContexto(idUsuario, 1L, null);
        a.asignarIdentidad(5L, UUID.randomUUID(), OffsetDateTime.now());
        return a;
    }

    private static UsuarioActual usuario(long id, Rol rol) {
        return new UsuarioActual(id, UUID.randomUUID(), "u" + id + "@x.bo", 1L, rol);
    }

    @Test
    void sin_token_no_ve_la_url_completa() {
        assertFalse(AnalisisController.puedeVerUrlCompleta(null, analisisDe(7L)));
    }

    @Test
    void el_dueno_y_el_admin_si() {
        assertTrue(AnalisisController.puedeVerUrlCompleta(usuario(7L, Rol.USUARIO), analisisDe(7L)));
        assertTrue(AnalisisController.puedeVerUrlCompleta(usuario(1L, Rol.ADMIN), analisisDe(7L)));
    }

    @Test
    void otro_usuario_o_el_admin_de_su_empresa_no() {
        assertFalse(AnalisisController.puedeVerUrlCompleta(usuario(8L, Rol.USUARIO), analisisDe(7L)));
        assertFalse(AnalisisController.puedeVerUrlCompleta(usuario(9L, Rol.ADMIN_EMPRESA), analisisDe(7L)));
    }

    @Test
    void un_analisis_anonimo_no_es_de_nadie() {
        assertFalse(AnalisisController.puedeVerUrlCompleta(usuario(7L, Rol.USUARIO), analisisDe(null)));
    }

    @Test
    void sin_url_completa_queda_el_dominio_y_el_veredicto() {
        AnalisisResponse completa = AnalisisResponse.desde(analisisDe(7L));
        AnalisisResponse recortada = completa.sinUrlCompleta();

        assertEquals(URL, completa.url());
        assertNull(recortada.url());
        assertEquals("banco-falso.xyz", recortada.dominio());
        assertEquals(completa.resultado(), recortada.resultado());
        assertEquals(completa.nivelRiesgo(), recortada.nivelRiesgo());
        assertEquals(completa.indicadores(), recortada.indicadores());
    }
}

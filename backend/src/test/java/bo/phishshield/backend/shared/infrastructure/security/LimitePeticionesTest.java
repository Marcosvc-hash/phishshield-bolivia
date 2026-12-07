package bo.phishshield.backend.shared.infrastructure.security;

import jakarta.servlet.ServletException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/** Limite de peticiones por IP (S3): el contador y el filtro HTTP. */
class LimitePeticionesTest {

    /** Reloj que se puede adelantar a mano. */
    static class RelojManual extends Clock {
        Instant ahora = Instant.parse("2026-12-07T15:00:00Z");
        @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zona) { return this; }
        @Override public Instant instant() { return ahora; }
        void avanzar(Duration d) { ahora = ahora.plus(d); }
    }

    // ---- LimitadorPeticiones ----

    @Test
    void permite_20_por_minuto_y_rechaza_la_21() {
        LimitadorPeticiones limitador = new LimitadorPeticiones(20, new RelojManual());

        for (int i = 0; i < 20; i++) {
            assertTrue(limitador.intentar("login:1.2.3.4").permitida(), "peticion " + (i + 1));
        }
        LimitadorPeticiones.Decision d = limitador.intentar("login:1.2.3.4");

        assertFalse(d.permitida());
        assertEquals(60, d.segundosParaReintentar());
    }

    @Test
    void en_la_siguiente_ventana_vuelve_a_permitir() {
        RelojManual reloj = new RelojManual();
        LimitadorPeticiones limitador = new LimitadorPeticiones(2, reloj);
        limitador.intentar("k");
        limitador.intentar("k");
        reloj.avanzar(Duration.ofSeconds(45));
        LimitadorPeticiones.Decision bloqueada = limitador.intentar("k");
        assertFalse(bloqueada.permitida());
        assertEquals(15, bloqueada.segundosParaReintentar());

        reloj.avanzar(Duration.ofSeconds(15));

        assertTrue(limitador.intentar("k").permitida());
    }

    @Test
    void cada_ip_y_cada_ruta_tienen_su_propio_contador() {
        LimitadorPeticiones limitador = new LimitadorPeticiones(1, new RelojManual());

        assertTrue(limitador.intentar("login:1.1.1.1").permitida());
        assertTrue(limitador.intentar("login:2.2.2.2").permitida());
        assertTrue(limitador.intentar("analisis:1.1.1.1").permitida());
        assertFalse(limitador.intentar("login:1.1.1.1").permitida());
    }

    @Test
    void las_ventanas_vencidas_se_limpian() {
        RelojManual reloj = new RelojManual();
        LimitadorPeticiones limitador = new LimitadorPeticiones(5, reloj);
        for (int i = 0; i < 500; i++) {
            limitador.intentar("ip-" + i);
        }
        reloj.avanzar(Duration.ofMinutes(2));
        for (int i = 0; i < 600; i++) {
            limitador.intentar("nueva");
        }

        assertTrue(limitador.ventanasEnMemoria() < 10, "Quedaron " + limitador.ventanasEnMemoria());
    }

    @Test
    void el_limite_debe_ser_positivo() {
        assertThrows(IllegalArgumentException.class, () -> new LimitadorPeticiones(0, new RelojManual()));
    }

    // ---- Que rutas cuentan ----

    private static MockHttpServletRequest peticion(String metodo, String ruta) {
        MockHttpServletRequest p = new MockHttpServletRequest(metodo, ruta);
        p.setRemoteAddr("10.0.0.7");
        return p;
    }

    @Test
    void cuentan_login_registro_y_el_analisis_anonimo() {
        assertEquals(Optional.of("login"), LimitePeticionesFilter.grupoLimitado(peticion("POST", "/api/auth/login")));
        assertEquals(Optional.of("registro"), LimitePeticionesFilter.grupoLimitado(peticion("POST", "/api/auth/registro")));
        assertEquals(Optional.of("analisis"), LimitePeticionesFilter.grupoLimitado(peticion("POST", "/api/analisis")));
    }

    @Test
    void no_cuentan_el_analisis_con_token_ni_otras_rutas() {
        MockHttpServletRequest conToken = peticion("POST", "/api/analisis");
        conToken.addHeader("Authorization", "Bearer abc");

        assertTrue(LimitePeticionesFilter.grupoLimitado(conToken).isEmpty());
        assertTrue(LimitePeticionesFilter.grupoLimitado(peticion("GET", "/api/analisis/x")).isEmpty());
        assertTrue(LimitePeticionesFilter.grupoLimitado(peticion("POST", "/api/auth/refresh")).isEmpty());
        assertTrue(LimitePeticionesFilter.grupoLimitado(peticion("GET", "/api/auth/login")).isEmpty());
    }

    // ---- El filtro HTTP ----

    @Test
    void pasado_el_limite_responde_429_con_retry_after_y_json() throws ServletException, IOException {
        LimitePeticionesFilter filtro = new LimitePeticionesFilter(2, JsonMapper.builder().build());

        for (int i = 0; i < 2; i++) {
            MockHttpServletResponse ok = new MockHttpServletResponse();
            filtro.doFilter(peticion("POST", "/api/auth/login"), ok, new MockFilterChain());
            assertEquals(200, ok.getStatus());
        }
        MockHttpServletResponse respuesta = new MockHttpServletResponse();
        MockFilterChain cadena = new MockFilterChain();
        filtro.doFilter(peticion("POST", "/api/auth/login"), respuesta, cadena);

        assertEquals(429, respuesta.getStatus());
        assertNull(cadena.getRequest(), "No debio llegar al controlador");
        assertNotNull(respuesta.getHeader("Retry-After"));
        String cuerpo = respuesta.getContentAsString();
        assertTrue(cuerpo.contains("\"estado\":429"), cuerpo);
        assertTrue(cuerpo.contains("Demasiadas peticiones"), cuerpo);
    }
}

package bo.phishshield.qa.pruebas.application;

import bo.phishshield.qa.pruebas.dobles.DoblesQa;
import bo.phishshield.qa.pruebas.dobles.DoblesQa.EjecucionesEnMemoria;
import bo.phishshield.qa.pruebas.domain.model.AlcanceEjecucion;
import bo.phishshield.qa.pruebas.domain.model.AnalisisFallo;
import bo.phishshield.qa.pruebas.domain.model.AsistenteNoDisponibleException;
import bo.phishshield.qa.pruebas.domain.model.ContextoFallo;
import bo.phishshield.qa.pruebas.domain.model.CorreoDestino;
import bo.phishshield.qa.pruebas.domain.model.CorreoReporte;
import bo.phishshield.qa.pruebas.domain.model.DesenlaceCaso;
import bo.phishshield.qa.pruebas.domain.model.Ejecucion;
import bo.phishshield.qa.pruebas.domain.model.EstadoCaso;
import bo.phishshield.qa.pruebas.domain.model.SeleccionInvalidaException;
import bo.phishshield.qa.pruebas.domain.model.Suite;
import bo.phishshield.qa.pruebas.domain.model.TipoFallo;
import bo.phishshield.qa.pruebas.domain.port.out.AsistenteIAPort;
import bo.phishshield.qa.pruebas.domain.port.out.NotificadorCorreoPort;
import org.junit.jupiter.api.Test;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** El asistente de IA solo explica: nunca cambia el estado de los casos. */
class AsistenteQaUseCaseTest {

    private static final OffsetDateTime AHORA = OffsetDateTime.parse("2026-11-24T10:00:00-04:00");

    private final EjecucionesEnMemoria ejecuciones = new EjecucionesEnMemoria();
    private final List<ContextoFallo> consultados = new ArrayList<>();
    private boolean disponible = true;
    private boolean responde = true;

    private final AsistenteIAPort asistente = new AsistenteIAPort() {
        @Override
        public boolean estaDisponible() {
            return disponible;
        }

        @Override
        public Optional<AnalisisFallo> analizarFallo(ContextoFallo contexto) {
            consultados.add(contexto);
            return responde ? Optional.of(new AnalisisFallo("Falta BancoSol en las entidades", "Paso 1")) : Optional.empty();
        }

        @Override
        public Optional<String> resumirEjecucion(Ejecucion ejecucion) {
            return responde ? Optional.of("Resumen") : Optional.empty();
        }
    };

    private final NotificadorCorreoPort sinCorreo = new NotificadorCorreoPort() {
        @Override
        public boolean estaConfigurado() {
            return false;
        }

        @Override
        public void enviar(CorreoReporte correo) {
            fail("No debía enviar");
        }
    };

    private final AsistenteQaUseCase casoDeUso = new AsistenteQaUseCase(ejecuciones, asistente, sinCorreo);

    private Ejecucion terminadaConUnFail() {
        Ejecucion e = ejecuciones.guardar(Ejecucion.nueva(1L, Suite.SANITY, AlcanceEjecucion.SUITE_COMPLETA,
                new CorreoDestino("a@phishshield.bo"), "qa", Map.of(), List.of(
                        DoblesQa.caso("TC-SAN-001", Suite.SANITY, 1), DoblesQa.caso("TC-SAN-003", Suite.SANITY, 3)), AHORA));
        e.iniciar(AHORA);
        e.registrarResultado(DesenlaceCaso.aprobado("TC-SAN-001", AHORA, AHORA, List.of(), List.of()));
        e.registrarResultado(DesenlaceCaso.fallido("TC-SAN-003", TipoFallo.FUNCIONAL, "expected phishing", "Verificar",
                AHORA, AHORA, List.of(), List.of()));
        e.finalizar(AHORA);
        ejecuciones.guardar(e);
        return e;
    }

    @Test
    void informa_las_capacidades_opcionales() {
        assertTrue(casoDeUso.capacidades().asistenteDisponible());
        assertFalse(casoDeUso.capacidades().correoConfigurado());
    }

    @Test
    void analiza_un_fail_sin_tocar_su_estado() {
        Ejecucion e = terminadaConUnFail();

        AnalisisFallo analisis = casoDeUso.analizarFallo(e.getUuidPublico(), "tc-san-003");

        assertEquals("Falta BancoSol en las entidades", analisis.causaProbable());
        assertEquals("TC-SAN-003", consultados.getFirst().codigo());
        assertEquals(EstadoCaso.FAIL, ejecuciones.buscarPorUuid(e.getUuidPublico()).orElseThrow()
                .getResultados().get(1).getEstado(), "El asistente no cambia el estado");
    }

    @Test
    void solo_analiza_casos_en_fail() {
        Ejecucion e = terminadaConUnFail();

        assertThrows(SeleccionInvalidaException.class, () -> casoDeUso.analizarFallo(e.getUuidPublico(), "TC-SAN-001"));
        assertThrows(SeleccionInvalidaException.class, () -> casoDeUso.analizarFallo(e.getUuidPublico(), "TC-SAN-099"));
        assertTrue(consultados.isEmpty());
    }

    @Test
    void sin_asistente_o_sin_respuesta_avisa_que_no_esta_disponible() {
        Ejecucion e = terminadaConUnFail();

        responde = false;
        assertThrows(AsistenteNoDisponibleException.class, () -> casoDeUso.resumir(e.getUuidPublico()));

        disponible = false;
        AsistenteNoDisponibleException ex = assertThrows(AsistenteNoDisponibleException.class,
                () -> casoDeUso.analizarFallo(e.getUuidPublico(), "TC-SAN-003"));
        assertTrue(ex.getMessage().contains("ANTHROPIC_API_KEY"));
    }

}

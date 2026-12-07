package bo.phishshield.qa.pruebas.infrastructure.ejecutor;

import bo.phishshield.qa.pruebas.domain.model.DesenlaceCaso;
import bo.phishshield.qa.pruebas.domain.model.DestinoPruebas;
import bo.phishshield.qa.pruebas.domain.model.EstadoCaso;
import bo.phishshield.qa.pruebas.domain.model.EstadoPaso;
import bo.phishshield.qa.pruebas.domain.model.FinEjecucion;
import bo.phishshield.qa.pruebas.domain.model.PasoEjecutado;
import bo.phishshield.qa.pruebas.domain.model.PlanEjecucion;
import bo.phishshield.qa.pruebas.domain.model.Suite;
import bo.phishshield.qa.pruebas.domain.model.TipoFallo;
import bo.phishshield.qa.pruebas.domain.port.out.OyenteEjecucion;
import bo.phishshield.qa.pruebas.infrastructure.config.QaPropiedades;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Corre casos falsos con el JUnit Platform Launcher de verdad y comprueba
 * como se traduce cada desenlace.
 */
class JUnitEjecutorPruebasAdapterTest {

    private static final String BACKEND = "http://localhost:8080";
    private static final List<String> PERMITIDAS = List.of(BACKEND, "http://localhost:4200");

    /** Oyente que anota todo lo que recibe. */
    static class Anotador implements OyenteEjecucion {
        final Map<String, DesenlaceCaso> terminados = new LinkedHashMap<>();
        final Map<String, String> noEjecutados = new LinkedHashMap<>();

        @Override
        public void casoTerminado(DesenlaceCaso desenlace) {
            terminados.put(desenlace.codigo(), desenlace);
        }

        @Override
        public void casoNoEjecutado(String codigo, String motivo) {
            noEjecutados.put(codigo, motivo);
        }
    }

    private static JUnitEjecutorPruebasAdapter adaptador(String baseUrl, List<String> permitidas) {
        QaPropiedades propiedades = new QaPropiedades(baseUrl, null, permitidas, null, null,
                "http://localhost:8000", "target/qa-evidencias-prueba", "prueba");
        return new JUnitEjecutorPruebasAdapter(new RegistroCasosQA(List.of(CasosFalsosParaElEjecutor.class)),
                propiedades, new DestinoPruebas(baseUrl, null, permitidas), Clock.systemDefaultZone());
    }

    private static PlanEjecucion plan(String... codigos) {
        return new PlanEjecucion(UUID.randomUUID(), Suite.SMOKE, List.of(codigos), Map.of());
    }

    @Test
    void cada_desenlace_de_junit_se_traduce_al_estado_del_caso() {
        Anotador oyente = new Anotador();

        FinEjecucion fin = adaptador(BACKEND, PERMITIDAS).ejecutar(
                plan("TC-TST-001", "TC-TST-002", "TC-TST-003", "TC-TST-004", "TC-TST-005", "TC-TST-009"), oyente);

        assertEquals(FinEjecucion.COMPLETA, fin);

        DesenlaceCaso pasa = oyente.terminados.get("TC-TST-001");
        assertEquals(EstadoCaso.PASS, pasa.estado());
        assertEquals(1, pasa.pasos().size());
        assertEquals("todo bien", pasa.pasos().getFirst().resultadoObservado());

        DesenlaceCaso asercion = oyente.terminados.get("TC-TST-002");
        assertEquals(EstadoCaso.FAIL, asercion.estado());
        assertEquals(TipoFallo.FUNCIONAL, asercion.tipoFallo());
        assertEquals("Verificar el código HTTP", asercion.pasoFallido());
        assertEquals(EstadoPaso.FALLO, asercion.pasos().get(1).estado());
        assertTrue(asercion.pasos().get(1).resultadoObservado().startsWith("HTTP 500 | Código HTTP"));
        assertTrue(asercion.mensajeError().contains("expected: <200> but was: <500>"));

        DesenlaceCaso conexion = oyente.terminados.get("TC-TST-003");
        assertEquals(TipoFallo.INFRAESTRUCTURA, conexion.tipoFallo());

        assertTrue(oyente.noEjecutados.get("TC-TST-004").contains("QA_TEST_USER"),
                "Falta de configuración -> NOT_RUN con el motivo");

        DesenlaceCaso omitido = oyente.terminados.get("TC-TST-005");
        assertEquals(EstadoCaso.SKIPPED, omitido.estado());
        assertTrue(omitido.observacion().contains("No hay datos para comprobar"));

        assertEquals(JUnitEjecutorPruebasAdapter.NO_IMPLEMENTADO, oyente.noEjecutados.get("TC-TST-009"));
    }

    @Test
    void contra_una_url_fuera_de_la_lista_no_corre_ningun_caso() {
        Anotador oyente = new Anotador();

        adaptador("https://phishshield.bo", PERMITIDAS).ejecutar(plan("TC-TST-001", "TC-TST-002"), oyente);

        assertTrue(oyente.terminados.isEmpty());
        assertTrue(oyente.noEjecutados.get("TC-TST-001").contains("QA_URLS_PERMITIDAS"));
        assertTrue(oyente.noEjecutados.get("TC-TST-002").contains("https://phishshield.bo"));
    }

    @Test
    void con_la_lista_vacia_no_corre_ningun_caso() {
        Anotador oyente = new Anotador();

        adaptador(BACKEND, List.of()).ejecutar(plan("TC-TST-001"), oyente);

        assertTrue(oyente.terminados.isEmpty());
        assertTrue(oyente.noEjecutados.get("TC-TST-001").contains("vacía"));
    }

    @Test
    void detener_antes_de_empezar_deja_todo_sin_correr() {
        Anotador oyente = new Anotador();
        JUnitEjecutorPruebasAdapter ejecutor = adaptador(BACKEND, PERMITIDAS);
        PlanEjecucion plan = plan("TC-TST-001", "TC-TST-002");

        assertFalse(ejecutor.detener(plan.idEjecucion()), "Todavía no está corriendo");
        FinEjecucion fin = ejecutor.ejecutar(plan, oyente);

        assertEquals(FinEjecucion.DETENIDA, fin);
        assertTrue(oyente.terminados.isEmpty());
        assertEquals(JUnitEjecutorPruebasAdapter.DETENIDA, oyente.noEjecutados.get("TC-TST-002"));
    }

    /** DEF-003: un PDF no se copia a la evidencia y un texto con caracter nulo se limpia antes de guardarlo. */
    @Test
    void las_respuestas_binarias_no_van_a_la_evidencia_y_el_caracter_nulo_se_limpia() {
        assertTrue(ClienteApiQA.esBinario("application/pdf"));
        assertTrue(ClienteApiQA.esBinario("image/png"));
        assertFalse(ClienteApiQA.esBinario("application/json;charset=UTF-8"));
        assertFalse(ClienteApiQA.esBinario(null));

        PasoEjecutado paso = new PasoEjecutado(1, "Descargar", "ok", EstadoPaso.OK, null,
                "GET /pdf\n-> HTTP 200\n%PDF-1.7 \u0000\u0000 binario", java.time.OffsetDateTime.now());
        assertFalse(paso.detalleApi().contains("\u0000"));
        assertTrue(paso.detalleApi().startsWith("GET /pdf"));
    }

    @Test
    void la_evidencia_de_api_nunca_lleva_contrasenas_ni_tokens() {
        String enmascarado = ClienteApiQA.enmascarar(
                "{\"email\":\"qa@phishshield.bo\",\"contrasena\":\"Secreta123!\",\"tokenAcceso\":\"eyJabc.def\","
                        + "\"tokenRefresco\":\"r4nd0m\"}");

        assertFalse(enmascarado.contains("Secreta123!"));
        assertFalse(enmascarado.contains("eyJabc"));
        assertFalse(enmascarado.contains("r4nd0m"));
        assertTrue(enmascarado.contains("\"email\":\"qa@phishshield.bo\""));
        assertTrue(enmascarado.contains("\"contrasena\":\"***\""));
    }
}

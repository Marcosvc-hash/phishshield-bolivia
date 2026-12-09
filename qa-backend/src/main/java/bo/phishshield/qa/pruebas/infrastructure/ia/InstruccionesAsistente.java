package bo.phishshield.qa.pruebas.infrastructure.ia;

import bo.phishshield.qa.pruebas.domain.model.AnalisisFallo;
import bo.phishshield.qa.pruebas.domain.model.ContextoFallo;
import bo.phishshield.qa.pruebas.domain.model.Ejecucion;
import bo.phishshield.qa.pruebas.domain.model.MetricaRendimiento;
import bo.phishshield.qa.pruebas.domain.model.PasoEjecutado;
import bo.phishshield.qa.pruebas.domain.model.ResultadoCaso;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Textos que comparten los adaptadores del asistente de IA (Claude y las APIs
 * compatibles con OpenAI): el mensaje de sistema, lo que se pide para analizar
 * un FAIL o resumir una ejecucion, y los campos del JSON de respuesta.
 *
 * Cada adaptador decide como pedir ese JSON a su proveedor; los textos y los
 * campos son los mismos para todos.
 */
final class InstruccionesAsistente {

    static final String SISTEMA = """
            Eres un analista de calidad (QA) que ayuda a leer los resultados del Centro de Pruebas de
            PhishShield Bolivia, un detector de phishing (backend Spring Boot, frontend Angular, modelo de IA
            en Python, base PostgreSQL). Respondes en español sencillo, sin jerga innecesaria.
            El estado de cada caso (PASS, FAIL, SKIPPED, NOT_RUN) ya lo decidió la prueba automatizada: no lo
            cambies ni lo discutas. Los casos se clasifican solo por tipo de prueba (funcional o no funcional)
            y por suite; no uses las palabras "positivo" ni "negativo" para describir casos.
            Basa tus conclusiones solo en la evidencia que recibes y dilo cuando no alcance.""";

    static final String CAUSA_PROBABLE = "causaProbable";
    static final String EVIDENCIA = "evidencia";
    static final String RESUMEN = "resumen";

    private static final int MAXIMO_CONTEXTO = 12_000;
    private static final int MAXIMO_DETALLE_PASO = 800;

    private InstruccionesAsistente() {
    }

    /** Un campo de texto del JSON que se pide como respuesta. */
    record Campo(String nombre, String descripcion) {
    }

    /** Lo que se le pide al modelo: el mensaje del usuario y los campos del JSON de respuesta. */
    record Solicitud(String mensaje, List<Campo> campos) {

        /** Esquema JSON (objeto con todos los campos obligatorios y de tipo texto). */
        Map<String, Object> esquema() {
            Map<String, Object> propiedades = new LinkedHashMap<>();
            for (Campo c : campos) {
                propiedades.put(c.nombre(), Map.of("type", "string", "description", c.descripcion()));
            }
            return Map.of("type", "object", "properties", propiedades,
                    "required", List.copyOf(propiedades.keySet()), "additionalProperties", false);
        }

        /**
         * Para los proveedores sin esquema estricto: pide solo el objeto JSON,
         * sin bloques ``` ni texto alrededor, con estos campos.
         */
        String formatoRespuesta() {
            StringBuilder texto = new StringBuilder()
                    .append("Responde solo con un objeto JSON válido, sin bloques ``` y sin texto antes ni después, ")
                    .append("con exactamente estos campos de texto:\n");
            for (Campo c : campos) {
                texto.append("- \"").append(c.nombre()).append("\": ").append(c.descripcion()).append('\n');
            }
            return texto.toString();
        }
    }

    static Solicitud analisisFallo(ContextoFallo contexto) {
        StringBuilder texto = new StringBuilder()
                .append("Un caso del Centro de Pruebas terminó en FAIL. Propón la causa más probable y cita la ")
                .append("evidencia concreta que la respalda (paso, código HTTP, mensaje). Indica también si parece un ")
                .append("defecto de PhishShield o un problema del entorno.\n\n")
                .append("Caso: ").append(contexto.codigo()).append(" - ").append(contexto.nombreCaso()).append('\n')
                .append("Tipo de fallo informado: ").append(contexto.tipoFallo() == null ? "-" : contexto.tipoFallo().etiqueta()).append('\n')
                .append("Paso donde falló: ").append(nulo(contexto.pasoFallido())).append('\n')
                .append("Mensaje de error: ").append(nulo(contexto.mensajeError())).append("\n\nPasos registrados:\n");
        for (PasoEjecutado p : contexto.pasos()) {
            texto.append(p.numero()).append(". [").append(p.estado().name()).append("] ").append(p.descripcion())
                    .append(" -> ").append(nulo(p.resultadoObservado())).append('\n');
            if (p.detalleApi() != null) {
                texto.append("   Evidencia de API: ").append(recortar(p.detalleApi(), MAXIMO_DETALLE_PASO)).append('\n');
            }
        }
        return new Solicitud(recortar(texto.toString(), MAXIMO_CONTEXTO), List.of(
                new Campo(CAUSA_PROBABLE, "Causa más probable, en una o dos oraciones"),
                new Campo(EVIDENCIA, "Evidencia concreta que la respalda")));
    }

    static Solicitud resumenEjecucion(Ejecucion e) {
        var r = e.resumen();
        StringBuilder texto = new StringBuilder()
                .append("Escribe un resumen ejecutivo breve (máximo 6 oraciones) de esta ejecución para un docente ")
                .append("de Testing: qué se probó, qué pasó, qué falló y qué conviene revisar primero.\n\n")
                .append("Suite: ").append(e.getSuite().etiqueta()).append(" (").append(e.tipo().etiqueta()).append(")\n")
                .append("Estado: ").append(e.getEstado().name()).append(", resultado global: ")
                .append(e.getResultadoGlobal() == null ? "sin resultado" : e.getResultadoGlobal().etiqueta()).append('\n')
                .append("PASS ").append(r.pass()).append(", FAIL ").append(r.fail()).append(", SKIPPED ").append(r.skipped())
                .append(", NOT_RUN ").append(r.notRun()).append("\n\nCasos:\n");
        for (ResultadoCaso c : e.getResultados()) {
            texto.append("- ").append(c.getCodigo()).append(" ").append(c.getCaso().nombre()).append(": ")
                    .append(c.getEstado().name()).append(" - ").append(c.observacionResumida()).append('\n');
            for (MetricaRendimiento m : c.getMetricas()) {
                texto.append("    ").append(m.nombre()).append(m.escalon() == null ? "" : " (escalón " + m.escalon() + ")")
                        .append(" = ").append(m.valor().stripTrailingZeros().toPlainString()).append(' ').append(m.unidad())
                        .append(m.cumple() == null ? "" : (m.cumple() ? " (cumple)" : " (no cumple)")).append('\n');
            }
        }
        return new Solicitud(recortar(texto.toString(), MAXIMO_CONTEXTO), List.of(
                new Campo(RESUMEN, "Resumen ejecutivo en español")));
    }

    static AnalisisFallo leerAnalisisFallo(Map<String, Object> json) {
        return new AnalisisFallo(String.valueOf(json.get(CAUSA_PROBABLE)), String.valueOf(json.get(EVIDENCIA)));
    }

    static String leerResumen(Map<String, Object> json) {
        return String.valueOf(json.get(RESUMEN));
    }

    private static String nulo(String texto) {
        return texto == null || texto.isBlank() ? "-" : texto;
    }

    private static String recortar(String texto, int maximo) {
        return texto.length() <= maximo ? texto : texto.substring(0, maximo) + "… (recortado)";
    }
}

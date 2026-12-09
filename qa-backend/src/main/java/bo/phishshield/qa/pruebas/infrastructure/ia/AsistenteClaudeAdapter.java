package bo.phishshield.qa.pruebas.infrastructure.ia;

import bo.phishshield.qa.pruebas.domain.model.AnalisisFallo;
import bo.phishshield.qa.pruebas.domain.model.ContextoFallo;
import bo.phishshield.qa.pruebas.domain.model.Ejecucion;
import bo.phishshield.qa.pruebas.domain.port.out.AsistenteIAPort;
import bo.phishshield.qa.pruebas.infrastructure.config.AsistentePropiedades;
import bo.phishshield.qa.pruebas.infrastructure.ia.InstruccionesAsistente.Solicitud;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Asistente de IA del Centro de Pruebas con la Messages API de Anthropic
 * (Claude), por HTTP con RestClient: POST {url}/v1/messages.
 *
 * - Solo esta disponible si existe ANTHROPIC_API_KEY.
 * - Pide la respuesta en JSON con un esquema fijo (output_config.format).
 * - Activa el respaldo del servidor ante un rechazo (fallbacks: "default").
 * - Si la API no responde, rechaza o devuelve algo inesperado: log.warn y
 *   Optional.empty(), igual que el cliente del servicio de IA del analizador.
 * - Nunca decide PASS ni FAIL: solo explica lo que ya decidio la prueba.
 *
 * Los textos que se mandan estan en InstruccionesAsistente (los comparte con
 * AsistenteOpenAiCompatibleAdapter).
 */
public class AsistenteClaudeAdapter implements AsistenteIAPort {

    static final String VERSION_API = "2026-10-21";
    static final String BETA_RESPALDO = "server-side-fallback-2026-07-01";

    private static final Logger log = LoggerFactory.getLogger(AsistenteClaudeAdapter.class);
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<Map<String, Object>> MAPA = new TypeReference<>() { };

    private final AsistentePropiedades propiedades;
    private final RestClient http;

    public AsistenteClaudeAdapter(AsistentePropiedades propiedades) {
        this.propiedades = propiedades;
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofSeconds(10));
        fabrica.setReadTimeout(Duration.ofSeconds(120));
        this.http = RestClient.builder()
                .baseUrl(propiedades.urlEfectiva())
                .requestFactory(fabrica)
                .build();
    }

    @Override
    public boolean estaDisponible() {
        return propiedades.configurado();
    }

    public String modelo() {
        return propiedades.modeloEfectivo();
    }

    @Override
    public Optional<AnalisisFallo> analizarFallo(ContextoFallo contexto) {
        Solicitud solicitud = InstruccionesAsistente.analisisFallo(contexto);
        return pedir(solicitud.mensaje(), solicitud.esquema()).map(InstruccionesAsistente::leerAnalisisFallo);
    }

    @Override
    public Optional<String> resumirEjecucion(Ejecucion e) {
        Solicitud solicitud = InstruccionesAsistente.resumenEjecucion(e);
        return pedir(solicitud.mensaje(), solicitud.esquema()).map(InstruccionesAsistente::leerResumen);
    }

    /** Una llamada a la Messages API que devuelve el JSON pedido, o vacio si algo falla. */
    @SuppressWarnings("unchecked")
    Optional<Map<String, Object>> pedir(String mensaje, Map<String, Object> esquema) {
        if (!estaDisponible()) {
            return Optional.empty();
        }
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("model", propiedades.modeloEfectivo());
        cuerpo.put("max_tokens", 16000);
        cuerpo.put("system", InstruccionesAsistente.SISTEMA);
        cuerpo.put("messages", List.of(Map.of("role", "user", "content", mensaje)));
        cuerpo.put("output_config", Map.of("effort", "medium",
                "format", Map.of("type", "json_schema", "schema", esquema)));
        cuerpo.put("fallbacks", "default");
        try {
            Map<String, Object> respuesta = http.post()
                    .uri("/v1/messages")
                    .contentType(MediaType.APPLICATION_JSON)
                    .header("x-api-key", propiedades.clave())
                    .header("anthropic-version", VERSION_API)
                    .header("anthropic-beta", BETA_RESPALDO)
                    .body(cuerpo)
                    .retrieve()
                    .body(Map.class);
            if (respuesta == null) {
                log.warn("El asistente de IA devolvió una respuesta vacía");
                return Optional.empty();
            }
            Object motivo = respuesta.get("stop_reason");
            if ("refusal".equals(motivo)) {
                log.warn("El asistente de IA rechazó la solicitud (stop_reason refusal): {}", respuesta.get("stop_details"));
                return Optional.empty();
            }
            if ("max_tokens".equals(motivo)) {
                log.warn("La respuesta del asistente de IA se cortó por max_tokens");
                return Optional.empty();
            }
            String texto = ((List<Map<String, Object>>) respuesta.getOrDefault("content", List.of())).stream()
                    .filter(bloque -> "text".equals(bloque.get("type")))
                    .map(bloque -> String.valueOf(bloque.get("text")))
                    .reduce("", String::concat);
            if (texto.isBlank()) {
                log.warn("El asistente de IA no devolvió texto (stop_reason {})", motivo);
                return Optional.empty();
            }
            return Optional.of(JSON.readValue(texto, MAPA));
        } catch (RuntimeException ex) {
            // Incluye errores HTTP (401 clave invalida, 429, 5xx), timeouts y JSON mal formado
            log.warn("Asistente de IA no disponible ({}): {}", ex.getClass().getSimpleName(), ex.getMessage());
            return Optional.empty();
        }
    }
}

package bo.phishshield.qa.pruebas.infrastructure.ia;

import bo.phishshield.qa.pruebas.domain.model.AnalisisFallo;
import bo.phishshield.qa.pruebas.domain.model.ContextoFallo;
import bo.phishshield.qa.pruebas.domain.model.Ejecucion;
import bo.phishshield.qa.pruebas.domain.port.out.AsistenteIAPort;
import bo.phishshield.qa.pruebas.infrastructure.config.AsistentePropiedades;
import bo.phishshield.qa.pruebas.infrastructure.ia.InstruccionesAsistente.Campo;
import bo.phishshield.qa.pruebas.infrastructure.ia.InstruccionesAsistente.Solicitud;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Asistente de IA del Centro de Pruebas con cualquier API compatible con la
 * de OpenAI (Chat Completions), por HTTP con RestClient:
 * POST {QA_IA_API_URL}/chat/completions con model y messages, y se lee
 * choices[0].message.content. Sirve para proveedores gratuitos:
 * - Groq:   https://api.groq.com/openai/v1 (con clave)
 * - Ollama: http://localhost:11434/v1 (local, sin clave)
 * - Gemini: https://generativelanguage.googleapis.com/v1beta/openai (con clave)
 *
 * Se comporta igual que AsistenteClaudeAdapter:
 * - Manda los mismos textos (InstruccionesAsistente) y pide un JSON con los
 *   mismos campos (response_format json_object y la lista de campos en el
 *   mensaje de sistema, porque no todos los proveedores aceptan un esquema).
 * - Nunca decide PASS ni FAIL: solo explica lo que ya decidio la prueba.
 * - Si la API falla, rechaza, tarda o devuelve algo invalido (texto que no es
 *   JSON, JSON envuelto en ```, campos que faltan): log.warn y Optional.empty().
 * - Solo manda "Authorization: Bearer" si hay QA_IA_CLAVE. La clave nunca va
 *   al log: si aparece en un mensaje de error, se reemplaza por ***.
 */
public class AsistenteOpenAiCompatibleAdapter implements AsistenteIAPort {

    private static final Logger log = LoggerFactory.getLogger(AsistenteOpenAiCompatibleAdapter.class);
    private static final Duration LECTURA_POR_DEFECTO = Duration.ofSeconds(120);
    private static final int MAXIMO_ERROR_EN_LOG = 300;
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<Map<String, Object>> MAPA = new TypeReference<>() { };
    /** Lo mismo para RestClient (ParameterizedTypeReference ≈ typeof(Dictionary<string, object>) en C#). */
    private static final ParameterizedTypeReference<Map<String, Object>> RESPUESTA = new ParameterizedTypeReference<>() { };

    private final AsistentePropiedades propiedades;
    private final RestClient http;

    public AsistenteOpenAiCompatibleAdapter(AsistentePropiedades propiedades) {
        this(propiedades, LECTURA_POR_DEFECTO);
    }

    /** Con otro tiempo maximo de espera de la respuesta (las pruebas usan uno corto). */
    AsistenteOpenAiCompatibleAdapter(AsistentePropiedades propiedades, Duration lectura) {
        this.propiedades = propiedades;
        SimpleClientHttpRequestFactory fabrica = new SimpleClientHttpRequestFactory();
        fabrica.setConnectTimeout(Duration.ofSeconds(10));
        fabrica.setReadTimeout(lectura);
        // Sin baseUrl: la URL completa se arma en cada llamada, asi una URL mal
        // escrita solo apaga el asistente y nunca impide arrancar qa-backend.
        this.http = RestClient.builder().requestFactory(fabrica).build();
    }

    @Override
    public boolean estaDisponible() {
        return propiedades.configuradoOpenAi();
    }

    public String modelo() {
        return propiedades.modeloOpenAi();
    }

    @Override
    public Optional<AnalisisFallo> analizarFallo(ContextoFallo contexto) {
        return pedir(InstruccionesAsistente.analisisFallo(contexto)).map(InstruccionesAsistente::leerAnalisisFallo);
    }

    @Override
    public Optional<String> resumirEjecucion(Ejecucion e) {
        return pedir(InstruccionesAsistente.resumenEjecucion(e)).map(InstruccionesAsistente::leerResumen);
    }

    /** Una llamada a /chat/completions que devuelve el JSON pedido, o vacio si algo falla. */
    Optional<Map<String, Object>> pedir(Solicitud solicitud) {
        if (!estaDisponible()) {
            return Optional.empty();
        }
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("model", propiedades.modeloOpenAi());
        cuerpo.put("messages", List.of(
                Map.of("role", "system", "content", InstruccionesAsistente.SISTEMA + "\n\n" + solicitud.formatoRespuesta()),
                Map.of("role", "user", "content", solicitud.mensaje())));
        cuerpo.put("response_format", Map.of("type", "json_object"));
        try {
            Map<String, Object> respuesta = http.post()
                    .uri(URI.create(propiedades.urlOpenAi() + "/chat/completions"))
                    .contentType(MediaType.APPLICATION_JSON)
                    .headers(h -> {
                        if (propiedades.tieneClaveOpenAi()) {
                            h.setBearerAuth(propiedades.claveOpenAi().strip());
                        }
                    })
                    .body(cuerpo)
                    .retrieve()
                    .body(RESPUESTA);
            return leer(respuesta, solicitud.campos());
        } catch (RestClientResponseException ex) {
            // 401 clave invalida, 404 modelo inexistente, 429 limite gratuito, 5xx...
            log.warn("Asistente de IA ({}) no disponible: HTTP {} {}", propiedades.modeloOpenAi(),
                    ex.getStatusCode().value(), paraLog(ex.getResponseBodyAsString()));
            return Optional.empty();
        } catch (RuntimeException ex) {
            // Sin conexion, timeout, URL invalida o JSON mal formado
            log.warn("Asistente de IA ({}) no disponible ({}): {}", propiedades.modeloOpenAi(),
                    ex.getClass().getSimpleName(), paraLog(String.valueOf(ex.getMessage())));
            return Optional.empty();
        }
    }

    /** Lee choices[0].message.content y lo convierte en el JSON pedido, o vacio si no sirve. */
    private Optional<Map<String, Object>> leer(Map<String, Object> respuesta, List<Campo> campos) {
        if (respuesta == null || !(respuesta.get("choices") instanceof List<?> opciones) || opciones.isEmpty()
                || !(opciones.getFirst() instanceof Map<?, ?> primera)) {
            log.warn("El asistente de IA devolvió una respuesta sin choices");
            return Optional.empty();
        }
        Object motivo = primera.get("finish_reason");
        Map<?, ?> mensaje = primera.get("message") instanceof Map<?, ?> m ? m : Map.of();
        if ("content_filter".equals(motivo)
                || (mensaje.get("refusal") instanceof String rechazo && !rechazo.isBlank())) {
            log.warn("El asistente de IA rechazó la solicitud (finish_reason {})", motivo);
            return Optional.empty();
        }
        if ("length".equals(motivo)) {
            log.warn("La respuesta del asistente de IA se cortó por longitud (finish_reason length)");
            return Optional.empty();
        }
        String texto = mensaje.get("content") instanceof String s ? s.strip() : "";
        if (texto.isEmpty()) {
            log.warn("El asistente de IA no devolvió texto (finish_reason {})", motivo);
            return Optional.empty();
        }
        if (texto.startsWith("```")) {
            log.warn("El asistente de IA devolvió el JSON envuelto en ``` en lugar de un objeto JSON solo");
            return Optional.empty();
        }
        Map<String, Object> json = JSON.readValue(texto, MAPA);
        List<String> faltan = campos.stream().map(Campo::nombre)
                .filter(nombre -> !(json.get(nombre) instanceof String valor) || valor.isBlank())
                .toList();
        if (!faltan.isEmpty()) {
            log.warn("El JSON del asistente de IA no trae los campos de texto {}", faltan);
            return Optional.empty();
        }
        return Optional.of(json);
    }

    /** Primero oculta la clave (si aparece) y despues recorta, para no dejar un pedazo de ella. */
    private String paraLog(String texto) {
        String limpio = propiedades.tieneClaveOpenAi() ? texto.replace(propiedades.claveOpenAi().strip(), "***") : texto;
        return limpio.length() <= MAXIMO_ERROR_EN_LOG ? limpio : limpio.substring(0, MAXIMO_ERROR_EN_LOG) + "…";
    }
}

package bo.phishshield.qa.pruebas.infrastructure.ia;

import bo.phishshield.qa.pruebas.domain.model.AnalisisFallo;
import bo.phishshield.qa.pruebas.domain.model.ContextoFallo;
import bo.phishshield.qa.pruebas.domain.model.EstadoPaso;
import bo.phishshield.qa.pruebas.domain.model.PasoEjecutado;
import bo.phishshield.qa.pruebas.domain.model.TipoFallo;
import bo.phishshield.qa.pruebas.infrastructure.config.AsistentePropiedades;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * El adaptador para APIs compatibles con OpenAI (Groq, Ollama, Gemini) contra
 * un servidor local que imita POST /v1/chat/completions: revisa lo que se
 * manda (encabezados y cuerpo) y como se lee la respuesta.
 */
class AsistenteOpenAiCompatibleAdapterTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private HttpServer servidor;
    private final AtomicReference<String> cuerpoRecibido = new AtomicReference<>();
    private final AtomicReference<Map<String, List<String>>> encabezados = new AtomicReference<>();
    private final AtomicInteger llamadas = new AtomicInteger();
    private volatile int estado = 200;
    private volatile long demoraMs = 0;
    private volatile String respuesta;

    @BeforeEach
    void levantar() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/v1/chat/completions", intercambio -> {
            llamadas.incrementAndGet();
            cuerpoRecibido.set(new String(intercambio.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            encabezados.set(Map.copyOf(intercambio.getRequestHeaders()));
            if (demoraMs > 0) {
                try {
                    Thread.sleep(demoraMs);
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                }
            }
            byte[] bytes = respuesta.getBytes(StandardCharsets.UTF_8);
            intercambio.getResponseHeaders().add("Content-Type", "application/json");
            intercambio.sendResponseHeaders(estado, bytes.length);
            try (OutputStream salida = intercambio.getResponseBody()) {
                salida.write(bytes);
            } catch (IOException ex) {
                // El cliente ya corto la conexion (prueba del timeout)
            }
        });
        servidor.start();
    }

    @AfterEach
    void bajar() {
        servidor.stop(0);
    }

    private String url() {
        // Con barra al final a proposito: se quita igual que en QA_IA_API_URL
        return "http://127.0.0.1:" + servidor.getAddress().getPort() + "/v1/";
    }

    private static AsistentePropiedades propiedades(String url, String modelo, String clave) {
        return new AsistentePropiedades(null, modelo, url, "openai", clave);
    }

    private AsistenteOpenAiCompatibleAdapter adaptador(String clave) {
        return new AsistenteOpenAiCompatibleAdapter(propiedades(url(), "llama-3.3-70b-versatile", clave));
    }

    private static ContextoFallo contexto() {
        OffsetDateTime ahora = OffsetDateTime.now();
        return new ContextoFallo("TC-SAN-003", "Typosquatting de BancoSol", TipoFallo.FUNCIONAL,
                "expected: <phishing> but was: <seguro>", "Verificar el resultado", List.of(
                new PasoEjecutado(1, "Enviar POST /api/analisis", "HTTP 200, resultado = seguro", EstadoPaso.OK,
                        null, "POST http://localhost:8080/api/analisis\n-> HTTP 200", ahora)));
    }

    /** Respuesta de /chat/completions con el texto dado en choices[0].message.content. */
    private static String completado(String finishReason, String contenido) {
        return """
                {"id":"chatcmpl-1","object":"chat.completion","model":"llama-3.3-70b-versatile",
                 "choices":[{"index":0,"message":{"role":"assistant","content":%s},"finish_reason":"%s"}],
                 "usage":{"prompt_tokens":10,"completion_tokens":20,"total_tokens":30}}
                """.formatted(JSON.writeValueAsString(contenido), finishReason);
    }

    private static final String ANALISIS_VALIDO =
            "{\"causaProbable\":\"BancoSol no está entre las entidades\",\"evidencia\":\"Paso 1: resultado seguro\"}";

    @Test
    void sin_configuracion_no_esta_disponible_y_no_llama_a_la_api() {
        List<AsistentePropiedades> incompletas = List.of(
                propiedades(null, null, null),
                propiedades(url(), null, "clave"),               // falta el modelo
                propiedades(null, "llama-3.3-70b-versatile", "clave"),  // falta la URL
                propiedades("no es una url", "llama-3.3-70b-versatile", null));
        respuesta = completado("stop", ANALISIS_VALIDO);

        for (AsistentePropiedades p : incompletas) {
            AsistenteOpenAiCompatibleAdapter asistente = new AsistenteOpenAiCompatibleAdapter(p);
            assertFalse(asistente.estaDisponible(), p.toString());
            assertEquals(Optional.empty(), asistente.analizarFallo(contexto()));
        }
        assertEquals(0, llamadas.get());
    }

    @Test
    void manda_bearer_modelo_y_mensajes_y_lee_la_respuesta() {
        respuesta = completado("stop", ANALISIS_VALIDO);

        AsistenteOpenAiCompatibleAdapter asistente = adaptador("clave-de-prueba");
        assertTrue(asistente.estaDisponible());
        AnalisisFallo analisis = asistente.analizarFallo(contexto()).orElseThrow();

        assertEquals("BancoSol no está entre las entidades", analisis.causaProbable());
        assertEquals("Paso 1: resultado seguro", analisis.evidencia());
        assertEquals(List.of("Bearer clave-de-prueba"), encabezados.get().get("Authorization"));
        Map<String, Object> cuerpo = JSON.readValue(cuerpoRecibido.get(), new TypeReference<>() { });
        assertEquals("llama-3.3-70b-versatile", cuerpo.get("model"));
        assertEquals(Map.of("type", "json_object"), cuerpo.get("response_format"));
        @SuppressWarnings("unchecked")
        List<Map<String, String>> mensajes = (List<Map<String, String>>) cuerpo.get("messages");
        assertEquals(List.of("system", "user"), mensajes.stream().map(m -> m.get("role")).toList());
        assertTrue(mensajes.get(0).get("content").startsWith(InstruccionesAsistente.SISTEMA));
        assertTrue(mensajes.get(0).get("content").contains("\"causaProbable\""), "Pide los campos del JSON");
        assertTrue(mensajes.get(0).get("content").contains("\"evidencia\""));
        assertTrue(mensajes.get(1).get("content").contains("TC-SAN-003"));
        assertFalse(cuerpoRecibido.get().contains("clave-de-prueba"), "La clave va solo en el encabezado");
    }

    @Test
    void sin_clave_no_manda_authorization_como_ollama_local() {
        respuesta = completado("stop", ANALISIS_VALIDO);

        AsistenteOpenAiCompatibleAdapter asistente = adaptador("  ");

        assertTrue(asistente.estaDisponible());
        assertTrue(asistente.analizarFallo(contexto()).isPresent());
        assertNull(encabezados.get().get("Authorization"));
    }

    @Test
    void un_error_http_un_rechazo_o_un_json_invalido_devuelven_vacio_sin_lanzar() {
        AsistenteOpenAiCompatibleAdapter asistente = adaptador("clave");

        respuesta = completado("stop", "esto no es json");
        assertEquals(Optional.empty(), asistente.analizarFallo(contexto()));

        respuesta = completado("stop", "```json\n" + ANALISIS_VALIDO + "\n```");
        assertEquals(Optional.empty(), asistente.analizarFallo(contexto()), "JSON envuelto en ```");

        respuesta = completado("stop", "{\"causa\":\"otro nombre de campo\"}");
        assertEquals(Optional.empty(), asistente.analizarFallo(contexto()), "Faltan los campos pedidos");

        respuesta = completado("length", "{\"causaProbable\":\"cort");
        assertEquals(Optional.empty(), asistente.analizarFallo(contexto()));

        respuesta = completado("content_filter", "");
        assertEquals(Optional.empty(), asistente.analizarFallo(contexto()));

        respuesta = """
                {"choices":[{"index":0,"message":{"role":"assistant","content":null,"refusal":"No puedo ayudar"},
                 "finish_reason":"stop"}]}""";
        assertEquals(Optional.empty(), asistente.analizarFallo(contexto()));

        respuesta = "{\"choices\":[]}";
        assertEquals(Optional.empty(), asistente.analizarFallo(contexto()));

        respuesta = "esto tampoco es json";
        assertEquals(Optional.empty(), asistente.analizarFallo(contexto()));

        estado = 401;
        respuesta = "{\"error\":{\"message\":\"Invalid API Key: clave\",\"type\":\"invalid_request_error\"}}";
        assertEquals(Optional.empty(), asistente.analizarFallo(contexto()));

        estado = 429;
        respuesta = "{\"error\":{\"message\":\"Rate limit reached\"}}";
        assertEquals(Optional.empty(), asistente.analizarFallo(contexto()));

        estado = 500;
        respuesta = "error interno";
        assertEquals(Optional.empty(), asistente.analizarFallo(contexto()));
    }

    @Test
    void si_la_api_tarda_mas_que_el_timeout_devuelve_vacio_sin_lanzar() {
        respuesta = completado("stop", ANALISIS_VALIDO);
        demoraMs = 1_500;
        AsistenteOpenAiCompatibleAdapter asistente = new AsistenteOpenAiCompatibleAdapter(
                propiedades(url(), "llama-3.3-70b-versatile", "clave"), Duration.ofMillis(200));

        assertEquals(Optional.empty(), asistente.analizarFallo(contexto()));
        assertEquals(1, llamadas.get());
    }

    @Test
    void sin_servidor_devuelve_vacio_sin_lanzar() throws IOException {
        int puerto;
        try (ServerSocket libre = new ServerSocket(0)) {
            puerto = libre.getLocalPort();   // se cierra enseguida: nadie escucha ahi
        }
        AsistenteOpenAiCompatibleAdapter asistente = new AsistenteOpenAiCompatibleAdapter(
                propiedades("http://127.0.0.1:" + puerto + "/v1", "llama3.2", null));

        assertEquals(Optional.empty(), asistente.analizarFallo(contexto()));
    }
}

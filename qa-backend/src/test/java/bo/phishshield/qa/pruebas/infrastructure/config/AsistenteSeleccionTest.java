package bo.phishshield.qa.pruebas.infrastructure.config;

import bo.phishshield.qa.pruebas.domain.port.out.AsistenteIAPort;
import bo.phishshield.qa.pruebas.infrastructure.config.AsistentePropiedades.Proveedor;
import bo.phishshield.qa.pruebas.infrastructure.ia.AsistenteApagadoAdapter;
import bo.phishshield.qa.pruebas.infrastructure.ia.AsistenteClaudeAdapter;
import bo.phishshield.qa.pruebas.infrastructure.ia.AsistenteOpenAiCompatibleAdapter;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Que adaptador del asistente de IA arma QaConfig segun QA_IA_PROVEEDOR, y
 * como se leen las propiedades del bloque tqa.asistente. Sin levantar Spring.
 */
class AsistenteSeleccionTest {

    private final QaConfig config = new QaConfig();

    /** Lee tqa.asistente con el mismo Binder que usa Spring al arrancar. */
    private static AsistentePropiedades leer(Map<String, String> valores) {
        return new Binder(new MapConfigurationPropertySource(valores))
                .bindOrCreate("tqa.asistente", AsistentePropiedades.class);
    }

    @Test
    void sin_proveedor_o_con_claude_usa_el_adaptador_de_claude_como_antes() {
        AsistentePropiedades sinProveedor = leer(Map.of("tqa.asistente.clave", "clave-anthropic"));
        AsistentePropiedades conClaude = leer(Map.of("tqa.asistente.proveedor", " Claude ",
                "tqa.asistente.clave", "clave-anthropic"));

        for (AsistentePropiedades p : List.of(sinProveedor, conClaude)) {
            AsistenteIAPort asistente = config.asistenteIA(p);
            assertInstanceOf(AsistenteClaudeAdapter.class, asistente);
            assertTrue(asistente.estaDisponible());
            assertEquals("claude-opus-5-5", ((AsistenteClaudeAdapter) asistente).modelo());
            assertEquals("https://api.anthropic.com", p.urlEfectiva());
        }
    }

    @Test
    void sin_nada_configurado_queda_claude_apagado() {
        AsistentePropiedades p = leer(Map.of());

        AsistenteIAPort asistente = config.asistenteIA(p);

        assertEquals(Proveedor.CLAUDE, p.proveedorEfectivo());
        assertInstanceOf(AsistenteClaudeAdapter.class, asistente);
        assertFalse(asistente.estaDisponible());
    }

    @Test
    void con_openai_usa_el_adaptador_compatible() {
        AsistentePropiedades p = leer(Map.of("tqa.asistente.proveedor", "openai",
                "tqa.asistente.url", "https://api.groq.com/openai/v1/",
                "tqa.asistente.modelo", "llama-3.3-70b-versatile",
                "tqa.asistente.clave-openai", "clave-groq"));

        AsistenteIAPort asistente = config.asistenteIA(p);

        assertInstanceOf(AsistenteOpenAiCompatibleAdapter.class, asistente);
        assertTrue(asistente.estaDisponible());
        assertEquals("llama-3.3-70b-versatile", ((AsistenteOpenAiCompatibleAdapter) asistente).modelo());
        assertEquals("https://api.groq.com/openai/v1", p.urlOpenAi());
        assertTrue(p.tieneClaveOpenAi());
    }

    @Test
    void con_openai_sin_url_o_sin_modelo_queda_apagado_sin_valores_por_defecto() {
        AsistentePropiedades sinNada = leer(Map.of("tqa.asistente.proveedor", "openai",
                "tqa.asistente.clave", "clave-anthropic"));
        AsistentePropiedades sinModelo = leer(Map.of("tqa.asistente.proveedor", "openai",
                "tqa.asistente.url", "http://localhost:11434/v1"));

        assertEquals(List.of("QA_IA_API_URL", "QA_IA_MODELO"), sinNada.faltantesOpenAi());
        assertEquals(List.of("QA_IA_MODELO"), sinModelo.faltantesOpenAi());
        for (AsistentePropiedades p : List.of(sinNada, sinModelo)) {
            AsistenteIAPort asistente = config.asistenteIA(p);
            assertInstanceOf(AsistenteOpenAiCompatibleAdapter.class, asistente);
            assertFalse(asistente.estaDisponible(), "La clave de Anthropic no sirve para openai");
        }
    }

    @Test
    void un_proveedor_desconocido_deja_el_asistente_apagado_sin_fallar() {
        AsistentePropiedades p = leer(Map.of("tqa.asistente.proveedor", "gpt",
                "tqa.asistente.clave", "clave-anthropic",
                "tqa.asistente.url", "https://api.groq.com/openai/v1",
                "tqa.asistente.modelo", "llama-3.3-70b-versatile"));

        AsistenteIAPort asistente = assertDoesNotThrow(() -> config.asistenteIA(p));

        assertEquals(Proveedor.DESCONOCIDO, p.proveedorEfectivo());
        assertInstanceOf(AsistenteApagadoAdapter.class, asistente);
        assertFalse(asistente.estaDisponible());
        assertTrue(asistente.analizarFallo(null).isEmpty());
        assertTrue(asistente.resumirEjecucion(null).isEmpty());
    }

    @Test
    void las_claves_no_aparecen_en_to_string() {
        AsistentePropiedades p = new AsistentePropiedades("clave-anthropic-secreta", "m", "https://x.test",
                "openai", "clave-openai-secreta");

        String texto = p.toString();

        assertFalse(texto.contains("clave-anthropic-secreta"));
        assertFalse(texto.contains("clave-openai-secreta"));
        assertTrue(texto.contains("claveOpenAi=***"));
    }

    @Test
    void el_constructor_corto_sigue_siendo_solo_claude() {
        AsistentePropiedades p = new AsistentePropiedades("clave", null, null);

        assertEquals(Proveedor.CLAUDE, p.proveedorEfectivo());
        assertTrue(p.configurado());
        assertFalse(p.tieneClaveOpenAi());
    }
}

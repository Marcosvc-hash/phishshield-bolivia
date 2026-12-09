package bo.phishshield.qa.pruebas.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Asistente de IA del Centro de Pruebas (bloque tqa.asistente). Es opcional:
 * si no esta configurado, la pantalla oculta sus funciones. Las claves nunca
 * se escriben en el log ni en toString().
 *
 * Proveedores (QA_IA_PROVEEDOR):
 * - "claude" (por defecto): Messages API de Anthropic. Se activa con
 *   ANTHROPIC_API_KEY; QA_IA_MODELO y QA_IA_API_URL son opcionales.
 * - "openai": cualquier API compatible con OpenAI (Groq, Ollama, Gemini...).
 *   QA_IA_API_URL y QA_IA_MODELO son obligatorios (sin valores por defecto) y
 *   QA_IA_CLAVE es opcional (Ollama local no la usa).
 * - Otro valor: el asistente queda apagado (QaConfig lo avisa con log.warn).
 *
 * @param clave       ANTHROPIC_API_KEY (solo para "claude")
 * @param modelo      QA_IA_MODELO (en "claude", por defecto claude-opus-5-5)
 * @param url         QA_IA_API_URL (en "claude", por defecto https://api.anthropic.com)
 * @param proveedor   QA_IA_PROVEEDOR ("claude" u "openai"; vacio = "claude")
 * @param claveOpenAi QA_IA_CLAVE (solo para "openai"; opcional)
 */
@ConfigurationProperties("tqa.asistente")
public record AsistentePropiedades(String clave, String modelo, String url, String proveedor, String claveOpenAi) {

    /** Proveedor del asistente segun QA_IA_PROVEEDOR. */
    public enum Proveedor { CLAUDE, OPENAI, DESCONOCIDO }

    /**
     * @ConstructorBinding: Spring llena este constructor (el completo) desde
     * application.yaml, porque el record tiene otro mas corto. En .NET seria
     * como elegir con que constructor se crea un objeto de IOptions.
     */
    @ConstructorBinding
    public AsistentePropiedades {
    }

    /** Solo Claude, como antes de existir QA_IA_PROVEEDOR. */
    public AsistentePropiedades(String clave, String modelo, String url) {
        this(clave, modelo, url, null, null);
    }

    public Proveedor proveedorEfectivo() {
        if (vacio(proveedor)) {
            return Proveedor.CLAUDE;
        }
        return switch (proveedor.strip().toLowerCase(Locale.ROOT)) {
            case "claude" -> Proveedor.CLAUDE;
            case "openai" -> Proveedor.OPENAI;
            default -> Proveedor.DESCONOCIDO;
        };
    }

    // --- Claude ---

    public boolean configurado() {
        return clave != null && !clave.isBlank();
    }

    public String modeloEfectivo() {
        return modelo == null || modelo.isBlank() ? "claude-opus-5-5" : modelo.strip();
    }

    public String urlEfectiva() {
        return url == null || url.isBlank() ? "https://api.anthropic.com" : url.strip().replaceAll("/+$", "");
    }

    // --- API compatible con OpenAI ---

    /** Variables obligatorias que faltan (o no son validas) para el proveedor "openai". */
    public List<String> faltantesOpenAi() {
        List<String> faltan = new ArrayList<>();
        if (urlOpenAi() == null || !esUrlHttp(urlOpenAi())) {
            faltan.add("QA_IA_API_URL");
        }
        if (modeloOpenAi() == null) {
            faltan.add("QA_IA_MODELO");
        }
        return faltan;
    }

    public boolean configuradoOpenAi() {
        return faltantesOpenAi().isEmpty();
    }

    /** QA_IA_API_URL sin barras al final, o null si no hay (en "openai" no hay valor por defecto). */
    public String urlOpenAi() {
        return vacio(url) ? null : url.strip().replaceAll("/+$", "");
    }

    /** QA_IA_MODELO, o null si no hay (en "openai" no hay valor por defecto). */
    public String modeloOpenAi() {
        return vacio(modelo) ? null : modelo.strip();
    }

    public boolean tieneClaveOpenAi() {
        return !vacio(claveOpenAi);
    }

    @Override
    public String toString() {
        return "AsistentePropiedades[proveedor=" + proveedor + ", clave=" + (configurado() ? "***" : "(vacia)")
                + ", modelo=" + modelo + ", url=" + url
                + ", claveOpenAi=" + (tieneClaveOpenAi() ? "***" : "(vacia)") + "]";
    }

    private static boolean vacio(String texto) {
        return texto == null || texto.isBlank();
    }

    private static boolean esUrlHttp(String texto) {
        try {
            URI uri = URI.create(texto);
            return ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))
                    && uri.getHost() != null;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }
}

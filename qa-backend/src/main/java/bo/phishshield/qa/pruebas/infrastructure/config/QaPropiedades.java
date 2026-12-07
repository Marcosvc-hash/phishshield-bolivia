package bo.phishshield.qa.pruebas.infrastructure.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * Configuracion de las pruebas (bloque tqa del application.yaml). Los valores
 * salen de variables de entorno (ver qa-backend/.env.example):
 *
 *   QA_BASE_URL          backend de PhishShield que se prueba (por defecto http://localhost:8080)
 *   QA_FRONTEND_URL      frontend de PhishShield que se prueba (por defecto http://localhost:4200)
 *   QA_URLS_PERMITIDAS   lista separada por comas; las dos URL anteriores deben estar aqui
 *   QA_TEST_USER         administrador de prueba DE PHISHSHIELD (no el del TQA)
 *   QA_TEST_PASSWORD     su contrasena (nunca se escribe en la evidencia ni en el log)
 *   QA_IA_URL            servicio de IA de PhishShield (por defecto http://localhost:8000)
 *   QA_EVIDENCIAS_DIR    carpeta de evidencias y reportes (ignorada por git)
 *   QA_AMBIENTE          nombre del ambiente que sale en los reportes
 *
 * Es un record: equivale a una clase de C# con propiedades init-only. Spring
 * convierte "a,b" en List&lt;String&gt; solo (como IOptions&lt;T&gt; con un arreglo).
 */
@ConfigurationProperties("tqa")
public record QaPropiedades(
        String baseUrl,
        String frontendUrl,
        List<String> urlsPermitidas,
        String usuario,
        String contrasena,
        String iaUrl,
        String carpetaEvidencias,
        String ambiente
) {

    public QaPropiedades {
        urlsPermitidas = urlsPermitidas == null ? List.of() : List.copyOf(urlsPermitidas);
    }

    /** Sin la contrasena: un record la imprimiria en el toString() por defecto. */
    @Override
    public String toString() {
        return "QaPropiedades[baseUrl=" + baseUrl + ", frontendUrl=" + frontendUrl
                + ", urlsPermitidas=" + urlsPermitidas + ", usuario=" + usuario
                + ", contrasena=" + (contrasena == null || contrasena.isBlank() ? "(vacia)" : "***")
                + ", iaUrl=" + iaUrl + ", carpetaEvidencias=" + carpetaEvidencias + ", ambiente=" + ambiente + "]";
    }
}

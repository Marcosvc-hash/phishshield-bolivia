package bo.phishshield.qa.pruebas.domain.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * A que PhishShield apuntan las pruebas y si esta permitido probarlo.
 *
 * Las pruebas crean empresas, analisis y alertas en el sistema probado. Para
 * no ensuciar una instalacion real por error, QA_BASE_URL y QA_FRONTEND_URL
 * deben figurar en la lista QA_URLS_PERMITIDAS. Con la lista vacia no se
 * permite nada (opcion segura por defecto).
 *
 * Esta revision solo mira las URL: el TQA no puede saber a que base esta
 * conectado PhishShield. Por eso PhishShield se levanta contra phishshield_qa
 * (backend/herramientas/levantar-backend-qa.ps1) y solo esas URL se permiten.
 *
 * Una URL vacia no se revisa: los casos que la necesitan quedan NOT_RUN.
 */
public record DestinoPruebas(String baseUrl, String frontendUrl, List<String> urlsPermitidas) {

    public DestinoPruebas {
        baseUrl = normalizar(baseUrl);
        frontendUrl = normalizar(frontendUrl);
        List<String> limpias = new ArrayList<>();
        if (urlsPermitidas != null) {
            for (String url : urlsPermitidas) {
                String normal = normalizar(url);
                if (!normal.isEmpty()) {
                    limpias.add(normal);
                }
            }
        }
        urlsPermitidas = List.copyOf(limpias);
    }

    /** null si se puede probar; si no, el motivo para mostrarlo en pantalla y en cada caso. */
    public String motivoBloqueo() {
        if (urlsPermitidas.isEmpty()) {
            return "QA_URLS_PERMITIDAS está vacía: configure en qa-backend/.env las URL de PhishShield "
                    + "que se pueden probar (las de la instalación levantada contra phishshield_qa).";
        }
        List<String> fuera = new ArrayList<>();
        if (!baseUrl.isEmpty() && !urlsPermitidas.contains(baseUrl)) {
            fuera.add("QA_BASE_URL (" + baseUrl + ")");
        }
        if (!frontendUrl.isEmpty() && !urlsPermitidas.contains(frontendUrl)) {
            fuera.add("QA_FRONTEND_URL (" + frontendUrl + ")");
        }
        if (fuera.isEmpty()) {
            return null;
        }
        return String.join(" y ", fuera) + " no está en QA_URLS_PERMITIDAS: las pruebas no se ejecutan "
                + "para no ensuciar una instalación que no es de pruebas.";
    }

    public boolean permitido() {
        return motivoBloqueo() == null;
    }

    /** Sin espacios, sin barra final y en minusculas: http://LocalHost:8080/ = http://localhost:8080 */
    static String normalizar(String url) {
        if (url == null) {
            return "";
        }
        String limpia = url.strip().toLowerCase(Locale.ROOT);
        while (limpia.endsWith("/")) {
            limpia = limpia.substring(0, limpia.length() - 1);
        }
        return limpia;
    }
}

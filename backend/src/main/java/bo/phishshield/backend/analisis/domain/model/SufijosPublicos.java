package bo.phishshield.backend.analisis.domain.model;

import java.util.Optional;
import java.util.Set;

/**
 * Sufijos publicos de dos etiquetas: la parte de un dominio bajo la cual
 * cualquiera puede registrar un nombre propio.
 *
 * Es una seleccion de la Public Suffix List (publicsuffix.org) con lo que
 * importa en Bolivia y la region, mas los servicios de hosting gratuito
 * (seccion "private" de la PSL). Se eligio una lista propia en lugar de
 * agregar Guava: no suma dependencias y el dominio sigue sin librerias.
 *
 * Por que los hosting cuentan como sufijo: en bancounion.netlify.app quien
 * "registro" algo es el duenio de bancounion, no Netlify. Asi la lista negra
 * puede bloquear un sitio de Netlify sin bloquearlos todos, y
 * bancounion.netlify.app no cuenta como "un subdominio".
 */
public final class SufijosPublicos {

    /** Segundos niveles de paises. Sin ellos, bnb.com.bo pareceria tener un subdominio. */
    private static final Set<String> PAISES = Set.of(
            // Bolivia
            "com.bo", "gob.bo", "edu.bo", "org.bo", "net.bo", "mil.bo", "tv.bo", "web.bo",
            // Region
            "com.ar", "gob.ar", "com.br", "gov.br", "com.mx", "gob.mx", "com.pe", "gob.pe",
            "com.co", "gov.co", "com.uy", "com.py", "com.ve", "com.ec", "gob.ec", "com.cl",
            // Otros frecuentes
            "co.uk", "org.uk", "com.es", "com.au", "co.jp", "co.in", "com.cn", "co.za"
    );

    /**
     * Hosting gratuito donde cualquiera publica una pagina en minutos y sin
     * verificar identidad: el lugar preferido para clonar el login de un banco.
     */
    private static final Set<String> HOSTING_GRATUITO = Set.of(
            "netlify.app", "vercel.app", "github.io", "pages.dev", "workers.dev",
            "web.app", "firebaseapp.com", "blogspot.com", "wixsite.com", "weebly.com",
            "000webhostapp.com", "glitch.me", "ngrok-free.app", "ngrok.io", "ngrok.app",
            "herokuapp.com", "onrender.com", "replit.app", "repl.co", "surge.sh",
            "azurewebsites.net", "godaddysites.com", "webflow.io", "framer.website",
            "wordpress.com", "square.site", "carrd.co", "jimdosite.com", "netlify.com"
    );

    /**
     * Hosting gratuito que no es un sufijo publico: todas las paginas comparten
     * el mismo host y lo que cambia es la ruta (sites.google.com/view/...).
     */
    private static final Set<String> HOSTING_POR_RUTA = Set.of(
            "sites.google.com", "docs.google.com", "forms.gle"
    );

    private SufijosPublicos() {
    }

    /**
     * El sufijo publico del host: "mail.bnb.com.bo" devuelve "com.bo";
     * "bancounion.netlify.app" devuelve "netlify.app"; "premios.xyz" devuelve "xyz".
     */
    public static String de(String host) {
        String[] partes = host.split("\\.");
        if (partes.length >= 2) {
            String ultimasDos = partes[partes.length - 2] + "." + partes[partes.length - 1];
            if (PAISES.contains(ultimasDos) || HOSTING_GRATUITO.contains(ultimasDos)) {
                return ultimasDos;
            }
        }
        return partes[partes.length - 1];
    }

    /**
     * Si el host es de un hosting gratuito, cual: "x.netlify.app" devuelve
     * "netlify.app" y "sites.google.com" devuelve "sites.google.com".
     */
    public static Optional<String> hostingGratuito(String host) {
        if (HOSTING_POR_RUTA.contains(host)) {
            return Optional.of(host);
        }
        String sufijo = de(host);
        return HOSTING_GRATUITO.contains(sufijo) ? Optional.of(sufijo) : Optional.empty();
    }
}

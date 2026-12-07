package bo.phishshield.backend.analisis.domain.model;

import java.net.IDN;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Una URL ya parseada y normalizada. Se construye una sola vez por analisis
 * y las reglas heuristicas la interrogan sin volver a parsear la cadena.
 *
 * Lo que acepta ademas de una URL "normal":
 * - Sin esquema ("bnb.com.bo/login"): se le antepone https://, como hace el
 *   navegador al escribirla en la barra de direcciones.
 * - Dominio con letras no ASCII ("bnЬ.com.bo", con Ь cirilica): se convierte
 *   a punycode con IDN.toASCII ("xn--bn-nnc.com.bo"), que es lo que el
 *   navegador resuelve de verdad. Antes respondia 400 y el ataque quedaba sin
 *   analizar; ahora lo analiza y ReglaHomoglifo lo marca.
 * - Datos de acceso antes del host ("bnb.com.bo@evil.com"): se separan del
 *   host; el host real es evil.com (ver ReglaUserinfo).
 * - IP escrita en decimal, hexadecimal, octal o IPv6 (ver DireccionIp).
 */
public final class UrlAnalizada {

    private static final List<String> ESQUEMAS_VALIDOS = List.of("http", "https");
    private static final Pattern CON_ESQUEMA = Pattern.compile("^([a-zA-Z][a-zA-Z0-9+.-]*)://(.*)$", Pattern.DOTALL);
    /** "mailto:x", "javascript:x": un esquema sin //. "bnb.com.bo:8080" no cuenta (es un puerto). */
    private static final Pattern ESQUEMA_SIN_BARRAS = Pattern.compile("^([a-zA-Z][a-zA-Z0-9+.-]*):(?!\\d)");
    private static final Pattern HOST_VALIDO = Pattern.compile("^[a-z0-9_-]+(\\.[a-z0-9_-]+)*$");
    private static final Pattern HOST_IPV6 = Pattern.compile("^\\[[0-9a-f:.]+]$");
    private static final Pattern PUERTO = Pattern.compile("^\\d{1,5}$");

    private final String original;
    private final String normalizada;
    private final String esquema;
    private final String userInfo;
    private final String host;
    private final String ruta;

    private UrlAnalizada(String original, String normalizada, String esquema,
                         String userInfo, String host, String ruta) {
        this.original = original;
        this.normalizada = normalizada;
        this.esquema = esquema;
        this.userInfo = userInfo;
        this.host = host;
        this.ruta = ruta;
    }

    public static UrlAnalizada de(String texto) {
        if (texto == null || texto.isBlank()) {
            throw new UrlInvalidaException("La URL no puede estar vacía");
        }

        String escrita = texto.trim();
        String limpia = conEsquema(escrita);
        boolean esquemaAgregado = !limpia.equals(escrita);
        Matcher partes = CON_ESQUEMA.matcher(limpia);
        if (!partes.matches()) {
            throw new UrlInvalidaException("URL sin esquema o sin host: " + limpia);
        }
        String esquema = partes.group(1).toLowerCase(Locale.ROOT);
        if (!ESQUEMAS_VALIDOS.contains(esquema)) {
            throw new UrlInvalidaException("Esquema no soportado: " + esquema);
        }

        // Autoridad = todo hasta la primera / ? o #. Se separa a mano porque
        // URI.getHost() devuelve null con hosts Unicode o IP en octal.
        String resto = partes.group(2);
        int finAutoridad = primerIndice(resto, "/?#");
        String autoridad = resto.substring(0, finAutoridad);
        String despues = resto.substring(finAutoridad);

        int arroba = autoridad.lastIndexOf('@');
        String userInfo = arroba < 0 ? null : autoridad.substring(0, arroba);
        String hostYPuerto = autoridad.substring(arroba + 1);

        String hostEscrito = hostYPuerto;
        String puerto = null;
        int dosPuntos = hostYPuerto.lastIndexOf(':');
        if (dosPuntos >= 0 && dosPuntos > hostYPuerto.lastIndexOf(']')) {
            hostEscrito = hostYPuerto.substring(0, dosPuntos);
            puerto = hostYPuerto.substring(dosPuntos + 1);
            if (!PUERTO.matcher(puerto).matches()) {
                throw new UrlInvalidaException("Puerto no válido: " + limpia);
            }
        }

        String host = sinPuntoFinal(aAscii(hostEscrito, limpia).toLowerCase(Locale.ROOT));
        if (host.isEmpty()) {
            throw new UrlInvalidaException("URL sin esquema o sin host: " + limpia);
        }
        if (host.length() > 255) {
            throw new UrlInvalidaException("Dominio demasiado largo");
        }
        if (!HOST_VALIDO.matcher(host).matches() && !HOST_IPV6.matcher(host).matches()) {
            throw new UrlInvalidaException("El dominio tiene caracteres no válidos: " + limpia);
        }
        // Sin esquema, "hola" no es una direccion: se exige al menos un punto
        // (bnb.com.bo). Con esquema explicito se acepta http://intranet/.
        if (esquemaAgregado && !host.contains(".")) {
            throw new UrlInvalidaException("No parece una dirección web: " + escrita);
        }

        // Forma canonica: esquema y host en minusculas, host en ASCII, "/" si
        // no hay ruta. "HTTPS://BNB.com.bo" y "https://bnb.com.bo/" son la misma.
        String normalizada = esquema + "://"
                + (userInfo == null ? "" : userInfo + "@")
                + host
                + (puerto == null ? "" : ":" + puerto)
                + (despues.startsWith("/") ? despues : "/" + despues);

        try {
            URI uri = new URI(normalizada);
            String ruta = uri.getPath() == null ? "" : uri.getPath();
            return new UrlAnalizada(limpia, normalizada, esquema,
                    userInfo == null || userInfo.isEmpty() ? null : userInfo, host, ruta);
        } catch (URISyntaxException e) {
            throw new UrlInvalidaException("URL mal formada: " + limpia);
        }
    }

    /**
     * "bnb.com.bo/login" devuelve "https://bnb.com.bo/login". Lo que ya trae
     * esquema queda igual. "mailto:x@y" sigue sin // y se rechaza despues.
     */
    private static String conEsquema(String texto) {
        if (CON_ESQUEMA.matcher(texto).matches()) {
            return texto;
        }
        Matcher otro = ESQUEMA_SIN_BARRAS.matcher(texto);
        if (otro.find()) {
            throw new UrlInvalidaException("Esquema no soportado: " + otro.group(1).toLowerCase(Locale.ROOT));
        }
        return "https://" + texto;
    }

    /** "bnЬ.com.bo" devuelve "xn--bn-nnc.com.bo"; un host ASCII queda igual. */
    private static String aAscii(String host, String url) {
        if (host.chars().allMatch(c -> c < 128)) {
            return host;
        }
        try {
            return IDN.toASCII(host, IDN.ALLOW_UNASSIGNED);
        } catch (IllegalArgumentException e) {
            throw new UrlInvalidaException("El dominio tiene caracteres no válidos: " + url);
        }
    }

    private static int primerIndice(String texto, String caracteres) {
        for (int i = 0; i < texto.length(); i++) {
            if (caracteres.indexOf(texto.charAt(i)) >= 0) {
                return i;
            }
        }
        return texto.length();
    }

    /** "bnb.com.bo." devuelve "bnb.com.bo"; un host sin punto final queda igual. */
    private static String sinPuntoFinal(String host) {
        String resultado = host;
        while (resultado.endsWith(".")) {
            resultado = resultado.substring(0, resultado.length() - 1);
        }
        return resultado;
    }

    // ---- Preguntas que haran las reglas heuristicas ----

    public boolean usaHttps() {
        return "https".equals(esquema);
    }

    public boolean hostEsIpLiteral() {
        return getDireccionIp().isPresent();
    }

    /** La IP del host, en cualquiera de sus formas (192.168.1.1, 3232235777, 0xc0a80101, [::1]). */
    public Optional<DireccionIp> getDireccionIp() {
        return DireccionIp.de(host);
    }

    /** Devuelve el TLD con punto incluido: ".xyz", ".bo", ".com" */
    public String getTld() {
        if (hostEsIpLiteral()) {
            return "";
        }
        int ultimoPunto = host.lastIndexOf('.');
        return ultimoPunto < 0 ? "" : host.substring(ultimoPunto);
    }

    /**
     * El sufijo publico del host (ver SufijosPublicos).
     * "mail.banca.bnb.com.bo"  devuelve "com.bo"
     * "bancounion.netlify.app" devuelve "netlify.app"
     * "premios-tigo-bo.xyz"    devuelve "xyz"
     */
    public String getSufijoPublico() {
        return SufijosPublicos.de(host);
    }

    /**
     * El dominio que alguien efectivamente registro.
     * "mail.banca.bnb.com.bo" devuelve "bnb.com.bo"
     * Es el que hay que comparar contra entidades_suplantadas.
     */
    public String getDominioRegistrable() {
        if (hostEsIpLiteral()) {
            return host;
        }
        String sufijo = getSufijoPublico();
        if (host.length() <= sufijo.length()) {
            return host;
        }
        String resto = host.substring(0, host.length() - sufijo.length() - 1);
        String[] partes = resto.split("\\.");
        return partes[partes.length - 1] + "." + sufijo;
    }

    /**
     * Etiquetas que sobran por delante del dominio registrable.
     * "mail.banca.bnb.com.bo" devuelve 2
     * "bnb.com.bo"            devuelve 0
     */
    public int getCantidadSubdominios() {
        if (hostEsIpLiteral()) {
            return 0;
        }
        int etiquetasHost = host.split("\\.").length;
        int etiquetasRegistrable = getDominioRegistrable().split("\\.").length;
        return Math.max(0, etiquetasHost - etiquetasRegistrable);
    }

    /** Partes del host separadas por punto. Util para comparar con entidades conocidas. */
    public List<String> getEtiquetas() {
        return Arrays.asList(host.split("\\."));
    }

    /** Si el host es de un hosting gratuito, cual (ver SufijosPublicos). */
    public Optional<String> getHostingGratuito() {
        return SufijosPublicos.hostingGratuito(host);
    }

    /** El host como lo ve una persona: "xn--bn-nnc.com.bo" devuelve "bnЬ.com.bo". */
    public String getHostUnicode() {
        return IDN.toUnicode(host, IDN.ALLOW_UNASSIGNED);
    }

    /** Lo que escribio la persona (con https:// delante si no traia esquema). Es lo que se muestra. */
    public String getOriginal() { return original; }
    /** Forma canonica: esquema y host en minusculas, host en ASCII. Es la que se compara. */
    public String getNormalizada() { return normalizada; }
    public String getEsquema() { return esquema; }
    /** Lo que va antes de la @ en la autoridad ("bnb.com.bo" en https://bnb.com.bo@evil.com), o null. */
    public String getUserInfo() { return userInfo; }
    public String getHost() { return host; }
    public String getRuta() { return ruta; }
}

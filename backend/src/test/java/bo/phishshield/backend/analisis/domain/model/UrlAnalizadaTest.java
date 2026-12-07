package bo.phishshield.backend.analisis.domain.model;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UrlAnalizadaTest {

    /**
     * "dominio.com." (con un punto al final) es una forma valida de escribir
     * el mismo dominio. El host se guarda sin ese punto para que las reglas
     * comparen siempre contra la misma forma.
     */
    @Test
    void quita_el_punto_final_del_host() {
        UrlAnalizada url = UrlAnalizada.de("http://BNB-BO-Seguro.com./login");

        assertEquals("bnb-bo-seguro.com", url.getHost());
        assertEquals(".com", url.getTld());
        assertEquals("bnb-bo-seguro.com", url.getDominioRegistrable());
        assertEquals("/login", url.getRuta());
    }

    @Test
    void con_punto_final_el_host_es_el_mismo_que_sin_el() {
        assertEquals(UrlAnalizada.de("https://www.bnb.com.bo/").getHost(),
                UrlAnalizada.de("https://www.bnb.com.bo./").getHost());
    }

    /** Lo que escribio la persona se conserva tal cual: es lo que se guarda y se muestra. */
    @Test
    void conserva_la_url_original_como_se_escribio() {
        UrlAnalizada url = UrlAnalizada.de("  http://bnb-bo-seguro.com./login  ");

        assertEquals("http://bnb-bo-seguro.com./login", url.getOriginal());
    }

    // ---- Sin esquema ----

    @Test
    void sin_esquema_antepone_https() {
        UrlAnalizada url = UrlAnalizada.de("bnb.com.bo/login");

        assertEquals("https://bnb.com.bo/login", url.getOriginal());
        assertEquals("bnb.com.bo", url.getHost());
        assertTrue(url.usaHttps());
    }

    @Test
    void sin_esquema_un_puerto_no_se_confunde_con_un_esquema() {
        assertEquals("bnb.com.bo", UrlAnalizada.de("bnb.com.bo:8443/x").getHost());
    }

    @Test
    void sin_esquema_un_texto_sin_punto_no_es_una_direccion() {
        assertThrows(UrlInvalidaException.class, () -> UrlAnalizada.de("no-es-una-url"));
    }

    @Test
    void otros_esquemas_se_siguen_rechazando() {
        assertThrows(UrlInvalidaException.class, () -> UrlAnalizada.de("ftp://archivos.com"));
        assertThrows(UrlInvalidaException.class, () -> UrlAnalizada.de("javascript:alert(1)"));
        assertThrows(UrlInvalidaException.class, () -> UrlAnalizada.de("mailto:ana@bnb.com.bo"));
    }

    // ---- Forma normalizada ----

    @Test
    void la_forma_normalizada_ignora_mayusculas_del_host_y_la_barra_final() {
        assertEquals("https://bnb.com.bo/", UrlAnalizada.de("HTTPS://BNB.com.bo").getNormalizada());
        assertEquals("https://bnb.com.bo/", UrlAnalizada.de("https://bnb.com.bo/").getNormalizada());
        assertEquals("https://bnb.com.bo/Login?x=1", UrlAnalizada.de("bnb.com.bo/Login?x=1").getNormalizada());
    }

    // ---- Dominios internacionales (IDN) ----

    @Test
    void un_dominio_con_letra_cirilica_se_convierte_a_punycode() {
        UrlAnalizada url = UrlAnalizada.de("https://bnЬ.com.bo/login");

        assertEquals("xn--bn-nnc.com.bo", url.getHost());
        assertEquals("bnь.com.bo", url.getHostUnicode());
        assertEquals("https://bnЬ.com.bo/login", url.getOriginal());
        assertEquals("https://xn--bn-nnc.com.bo/login", url.getNormalizada());
    }

    @Test
    void un_dominio_con_caracteres_invalidos_es_rechazado() {
        assertThrows(UrlInvalidaException.class, () -> UrlAnalizada.de("https://bnb com.bo/"));
        assertThrows(UrlInvalidaException.class, () -> UrlAnalizada.de("https://bnb<.com.bo/"));
    }

    // ---- Arroba y puerto ----

    @Test
    void lo_que_va_antes_de_la_arroba_no_es_el_host() {
        UrlAnalizada url = UrlAnalizada.de("https://bnb.com.bo@evil-site.com/login");

        assertEquals("evil-site.com", url.getHost());
        assertEquals("bnb.com.bo", url.getUserInfo());
        assertEquals("/login", url.getRuta());
    }

    @Test
    void sin_arroba_no_hay_userinfo() {
        assertNull(UrlAnalizada.de("https://bnb.com.bo/login").getUserInfo());
    }

    @Test
    void el_puerto_no_es_parte_del_host() {
        assertEquals("evil.com", UrlAnalizada.de("http://evil.com:8080/x").getHost());
        assertThrows(UrlInvalidaException.class, () -> UrlAnalizada.de("http://evil.com:abc/x"));
    }

    // ---- IP y sufijos ----

    @Test
    void reconoce_ip_en_decimal_y_ipv6() {
        assertTrue(UrlAnalizada.de("http://3232235777/login").hostEsIpLiteral());
        assertTrue(UrlAnalizada.de("http://[::1]/x").hostEsIpLiteral());
        assertEquals("", UrlAnalizada.de("http://3232235777/").getTld());
    }

    @Test
    void un_hosting_gratuito_cuenta_como_sufijo_publico() {
        UrlAnalizada url = UrlAnalizada.de("https://bancounion.netlify.app/login");

        assertEquals("netlify.app", url.getSufijoPublico());
        assertEquals("bancounion.netlify.app", url.getDominioRegistrable());
        assertEquals(0, url.getCantidadSubdominios());
        assertEquals(Optional.of("netlify.app"), url.getHostingGratuito());
    }

    @Test
    void sites_google_es_hosting_gratuito_por_ruta() {
        assertEquals(Optional.of("sites.google.com"),
                UrlAnalizada.de("https://sites.google.com/view/x").getHostingGratuito());
        assertTrue(UrlAnalizada.de("https://www.google.com/").getHostingGratuito().isEmpty());
    }
}

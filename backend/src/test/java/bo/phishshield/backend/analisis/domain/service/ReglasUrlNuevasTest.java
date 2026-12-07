package bo.phishshield.backend.analisis.domain.service;

import bo.phishshield.backend.analisis.domain.model.DominioOficial;
import bo.phishshield.backend.analisis.domain.model.UrlAnalizada;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Reglas de URL agregadas en la Etapa 2 (V19) y el cambio de URL_IP_LITERAL. */
class ReglasUrlNuevasTest {

    private static Optional<String> evaluar(ReglaUrl regla, String url) {
        return regla.evaluar(UrlAnalizada.de(url));
    }

    @Nested
    class IpLiteral {
        private final ReglaIpLiteral regla = new ReglaIpLiteral();

        @Test
        void la_ip_de_siempre() {
            assertEquals(Optional.of("La dirección usa la IP 192.168.1.1 en lugar de un dominio"),
                    evaluar(regla, "http://192.168.1.1/"));
        }

        @Test
        void la_ip_escondida_en_decimal_o_hexadecimal_explica_cual_es() {
            assertEquals(Optional.of("La dirección esconde una IP escrita en forma decimal: 3232235777 es 192.168.1.1"),
                    evaluar(regla, "http://3232235777/login"));
            assertTrue(evaluar(regla, "http://0xc0a80101/").orElseThrow().contains("hexadecimal"));
        }

        @Test
        void ipv6() {
            assertTrue(evaluar(regla, "http://[2001:db8::1]/").orElseThrow().contains("IPv6"));
        }

        @Test
        void un_dominio_no_dispara() {
            assertTrue(evaluar(regla, "https://bnb.com.bo/").isEmpty());
        }
    }

    @Nested
    class Userinfo {
        private final ReglaUserinfo regla = new ReglaUserinfo();

        @Test
        void arroba_antes_del_host() {
            assertEquals("URL_USERINFO", regla.codigo());
            assertEquals(Optional.of("Hay una arroba antes del dominio: el navegador ignora 'bnb.com.bo' y abre evil-site.com"),
                    evaluar(regla, "https://bnb.com.bo@evil-site.com/login"));
        }

        @Test
        void una_arroba_en_la_ruta_o_la_query_no_cuenta() {
            assertTrue(evaluar(regla, "https://medium.com/@autor/nota").isEmpty());
            assertTrue(evaluar(regla, "https://bnb.com.bo/contacto?correo=ana@bnb.com.bo").isEmpty());
        }
    }

    @Nested
    class Acortador {
        private final ReglaAcortador regla = new ReglaAcortador();

        @Test
        void bit_ly_y_tinyurl() {
            assertEquals("URL_ACORTADOR", regla.codigo());
            assertTrue(evaluar(regla, "https://bit.ly/3abcd").orElseThrow().contains("bit.ly"));
            assertTrue(evaluar(regla, "https://www.tinyurl.com/x").isPresent());
        }

        @Test
        void un_sitio_normal_no_dispara() {
            assertTrue(evaluar(regla, "https://bitly-noticias.com/").isEmpty());
        }
    }

    @Nested
    class Homoglifo {
        private final ReglaHomoglifo regla = new ReglaHomoglifo();

        @Test
        void la_b_cirilica_se_lee_como_bnb() {
            assertEquals("URL_HOMOGLIFO", regla.codigo());
            assertEquals(Optional.of("El dominio bnь.com.bo usa caracteres de otro alfabeto, que se lee como "
                            + "bnb.com.bo; el navegador abre en realidad xn--bn-nnc.com.bo"),
                    evaluar(regla, "https://bnЬ.com.bo/login"));
        }

        @Test
        void un_punycode_con_simbolo_raro_tambien_dispara() {
            // xn--bn-2rb.com.bo es "˨bn.com.bo" (U+02E8, no es una letra latina)
            assertTrue(evaluar(regla, "https://xn--bn-2rb.com.bo").isPresent());
        }

        @Test
        void la_enie_y_las_tildes_son_latinas() {
            assertTrue(evaluar(regla, "https://niño.bo/").isEmpty());
            assertTrue(evaluar(regla, "https://camión.com.bo/").isEmpty());
            assertTrue(evaluar(regla, "https://bnb.com.bo/").isEmpty());
        }
    }

    @Nested
    class HostingConMarca {
        private final ReglaHostingConMarca regla = new ReglaHostingConMarca(List.of(
                new DominioOficial("Banco Union", "bancounion.com.bo"),
                new DominioOficial("Banco Nacional de Bolivia", "bnb.com.bo"),
                new DominioOficial("Tigo Money", "tigo.com.bo"),
                new DominioOficial("Entel", "entel.bo"),
                new DominioOficial("Banco Ganadero", "bg.com.bo")),
                Set.of("bnb.github.io"));

        @Test
        void marca_en_el_host() {
            assertEquals("URL_HOSTING_MARCA", regla.codigo());
            assertEquals(Optional.of("Página en un hosting gratuito (netlify.app) que usa la marca 'bancounion' de Banco Union"),
                    evaluar(regla, "https://bancounion.netlify.app/login"));
            assertTrue(evaluar(regla, "https://tigo-money-premio.blogspot.com").isPresent());
        }

        @Test
        void marca_en_la_ruta() {
            assertTrue(evaluar(regla, "https://sites.google.com/view/bnb-bancaonline").isPresent());
        }

        @Test
        void dominio_oficial_completo_en_la_ruta() {
            assertTrue(evaluar(regla, "https://pagos.vercel.app/www.bnb.com.bo/ingreso").orElseThrow()
                    .contains("el dominio 'bnb.com.bo'"));
        }

        @Test
        void una_marca_larga_cuenta_dentro_de_una_palabra() {
            assertTrue(evaluar(regla, "https://bancounionbo.web.app/").isPresent());
        }

        @Test
        void una_marca_corta_dentro_de_otra_palabra_no_cuenta() {
            assertTrue(evaluar(regla, "https://clientela-feliz.wixsite.com/").isEmpty());   // "entel"
            assertTrue(evaluar(regla, "https://bg.github.io/").isEmpty());                  // marca de 2 letras
        }

        @Test
        void la_query_no_cuenta() {
            assertTrue(evaluar(regla, "https://mi-tienda.netlify.app/?ref=bnb").isEmpty());
        }

        @Test
        void fuera_de_un_hosting_gratuito_no_dispara() {
            assertTrue(evaluar(regla, "https://bancounion-verificacion.net/").isEmpty());
            assertTrue(evaluar(regla, "https://www.google.com/bnb").isEmpty());
        }

        @Test
        void un_sitio_de_la_lista_blanca_no_dispara() {
            assertTrue(evaluar(regla, "https://bnb.github.io/").isEmpty());
        }
    }
}

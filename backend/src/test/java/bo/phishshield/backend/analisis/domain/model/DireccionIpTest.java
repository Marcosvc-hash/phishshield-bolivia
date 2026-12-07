package bo.phishshield.backend.analisis.domain.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DireccionIpTest {

    private static DireccionIp ip(String host) {
        return DireccionIp.de(host).orElseThrow(() -> new AssertionError("No reconocio " + host));
    }

    @Test
    void reconoce_la_forma_de_siempre() {
        assertEquals(new DireccionIp("IPv4", "192.168.1.1"), ip("192.168.1.1"));
    }

    @Test
    void reconoce_la_ip_en_decimal() {
        assertEquals(new DireccionIp("decimal", "192.168.1.1"), ip("3232235777"));
    }

    @Test
    void reconoce_la_ip_en_hexadecimal() {
        assertEquals(new DireccionIp("hexadecimal", "192.168.1.1"), ip("0xc0a80101"));
        assertEquals(new DireccionIp("hexadecimal", "192.168.1.1"), ip("0xc0.0xa8.1.1"));
    }

    @Test
    void reconoce_la_ip_en_octal_y_abreviada() {
        assertEquals(new DireccionIp("octal", "192.168.1.1"), ip("0300.0250.1.1"));
        assertEquals(new DireccionIp("abreviada", "192.168.1.1"), ip("192.168.257"));
    }

    @Test
    void reconoce_ipv6() {
        assertEquals("IPv6", ip("[::1]").forma());
        assertEquals("IPv6", ip("[2001:db8::1]").forma());
    }

    @Test
    void un_dominio_no_es_ip() {
        assertTrue(DireccionIp.de("bnb.com.bo").isEmpty());
        assertTrue(DireccionIp.de("2024.com").isEmpty());
        assertTrue(DireccionIp.de("1.2.3.4.5").isEmpty());
        assertTrue(DireccionIp.de("09.1.1.1").isEmpty());   // 09 no es octal
    }
}

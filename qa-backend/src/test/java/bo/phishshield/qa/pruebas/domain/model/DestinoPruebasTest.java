package bo.phishshield.qa.pruebas.domain.model;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** La proteccion nueva: solo se prueba un PhishShield cuyas URL estan en QA_URLS_PERMITIDAS. */
class DestinoPruebasTest {

    private static final List<String> PERMITIDAS = List.of("http://localhost:8080", "http://localhost:4200");

    @Test
    void las_dos_urls_en_la_lista_estan_permitidas() {
        DestinoPruebas destino = new DestinoPruebas("http://localhost:8080", "http://localhost:4200", PERMITIDAS);

        assertTrue(destino.permitido());
        assertNull(destino.motivoBloqueo());
    }

    @Test
    void la_comparacion_ignora_espacios_barra_final_y_mayusculas() {
        DestinoPruebas destino = new DestinoPruebas(" HTTP://LocalHost:8080/ ", "http://localhost:4200//",
                List.of("http://localhost:8080/", " http://LOCALHOST:4200 "));

        assertTrue(destino.permitido());
        assertEquals("http://localhost:8080", destino.baseUrl());
    }

    @Test
    void un_backend_fuera_de_la_lista_se_bloquea_y_se_nombra() {
        DestinoPruebas destino = new DestinoPruebas("https://phishshield.bo", "http://localhost:4200", PERMITIDAS);

        assertFalse(destino.permitido());
        assertTrue(destino.motivoBloqueo().contains("QA_BASE_URL (https://phishshield.bo)"));
        assertFalse(destino.motivoBloqueo().contains("QA_FRONTEND_URL"));
    }

    @Test
    void un_frontend_fuera_de_la_lista_tambien_se_bloquea() {
        DestinoPruebas destino = new DestinoPruebas("http://localhost:8080", "http://localhost:4201", PERMITIDAS);

        assertTrue(destino.motivoBloqueo().contains("QA_FRONTEND_URL (http://localhost:4201)"));
    }

    @Test
    void un_puerto_distinto_no_es_la_misma_url() {
        assertFalse(new DestinoPruebas("http://localhost:8081", null, PERMITIDAS).permitido());
    }

    @Test
    void con_la_lista_vacia_no_se_permite_nada() {
        DestinoPruebas destino = new DestinoPruebas("http://localhost:8080", "http://localhost:4200", List.of());

        assertFalse(destino.permitido());
        assertTrue(destino.motivoBloqueo().contains("QA_URLS_PERMITIDAS está vacía"));
        assertFalse(new DestinoPruebas("http://localhost:8080", null, null).permitido());
    }

    @Test
    void una_url_vacia_no_se_revisa_porque_sus_casos_quedan_not_run() {
        DestinoPruebas destino = new DestinoPruebas("http://localhost:8080", "  ", PERMITIDAS);

        assertTrue(destino.permitido());
        assertEquals("", destino.frontendUrl());
    }
}

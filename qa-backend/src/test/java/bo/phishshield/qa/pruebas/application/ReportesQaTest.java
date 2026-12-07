package bo.phishshield.qa.pruebas.application;

import bo.phishshield.qa.pruebas.dobles.DoblesQa;
import bo.phishshield.qa.pruebas.dobles.DoblesQa.EjecucionesEnMemoria;
import bo.phishshield.qa.pruebas.domain.model.AlcanceEjecucion;
import bo.phishshield.qa.pruebas.domain.model.ArchivoEvidencia;
import bo.phishshield.qa.pruebas.domain.model.ArchivosReporte;
import bo.phishshield.qa.pruebas.domain.model.CorreoReporte;
import bo.phishshield.qa.pruebas.domain.model.CorreoDestino;
import bo.phishshield.qa.pruebas.domain.model.DesenlaceCaso;
import bo.phishshield.qa.pruebas.domain.model.Ejecucion;
import bo.phishshield.qa.pruebas.domain.model.EnvioCorreoException;
import bo.phishshield.qa.pruebas.domain.model.EstadoCorreo;
import bo.phishshield.qa.pruebas.domain.model.EvidenciaNoEncontradaException;
import bo.phishshield.qa.pruebas.domain.model.FormatoReporte;
import bo.phishshield.qa.pruebas.domain.model.ReporteNoDisponibleException;
import bo.phishshield.qa.pruebas.domain.model.Suite;
import bo.phishshield.qa.pruebas.domain.port.out.EvidenciasPort;
import bo.phishshield.qa.pruebas.domain.port.out.GeneradorReportePort;
import bo.phishshield.qa.pruebas.domain.port.out.NotificadorCorreoPort;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** PublicarResultados y ObtenerReporte con un generador y un disco en memoria. */
class ReportesQaTest {

    private static final OffsetDateTime AHORA = OffsetDateTime.parse("2026-11-24T10:00:00-04:00");

    /** "Disco" en memoria: el generador escribe aqui y EvidenciasPort lee de aqui. */
    private final Map<String, byte[]> disco = new HashMap<>();
    private int generados;
    private boolean generadorRoto;

    private final GeneradorReportePort generador = e -> {
        if (generadorRoto) {
            throw new IllegalStateException("disco lleno");
        }
        generados++;
        String pdf = e.getUuidPublico() + "/reporte-detallado.pdf";
        String html = e.getUuidPublico() + "/reporte-resumen.html";
        disco.put(pdf, "%PDF".getBytes(StandardCharsets.UTF_8));
        disco.put(html, "<!doctype html>".getBytes(StandardCharsets.UTF_8));
        return new ArchivosReporte(pdf, html);
    };
    private final EvidenciasPort evidencias = ruta -> Optional.ofNullable(disco.get(ruta))
            .map(bytes -> new ArchivoEvidencia(ruta.substring(ruta.indexOf('/') + 1), "application/octet-stream", bytes));

    private final EjecucionesEnMemoria ejecuciones = new EjecucionesEnMemoria();

    /** Notificador de correo en memoria: configurable y con falla opcional. */
    private boolean smtpConfigurado;
    private boolean smtpRoto;
    private final List<CorreoReporte> enviados = new ArrayList<>();
    private final NotificadorCorreoPort notificador = new NotificadorCorreoPort() {
        @Override
        public boolean estaConfigurado() {
            return smtpConfigurado;
        }

        @Override
        public void enviar(CorreoReporte correo) {
            if (smtpRoto) {
                throw new EnvioCorreoException("No se pudo enviar el correo a " + correo.destino() + " (535)", null);
            }
            enviados.add(correo);
        }
    };

    private PublicarResultadosUseCase publicar() {
        return new PublicarResultadosUseCase(ejecuciones, generador, notificador,
                Clock.fixed(AHORA.toInstant(), ZoneOffset.ofHours(-4)), ZoneId.of("America/La_Paz"));
    }

    private Ejecucion guardada(boolean terminada) {
        Ejecucion e = Ejecucion.nueva(1L, Suite.SMOKE, AlcanceEjecucion.SUITE_COMPLETA,
                new CorreoDestino("qa@phishshield.bo"), "qa", Map.of(),
                List.of(DoblesQa.caso("TC-SMK-001", Suite.SMOKE, 1)), AHORA);
        Ejecucion conId = ejecuciones.guardar(e);
        if (terminada) {
            conId.iniciar(AHORA);
            conId.registrarResultado(DesenlaceCaso.aprobado("TC-SMK-001", AHORA, AHORA.plusSeconds(1), List.of(), List.of()));
            conId.finalizar(AHORA.plusSeconds(2));
            ejecuciones.guardar(conId);
        }
        return conId;
    }

    @Test
    void al_terminar_se_generan_y_se_registran_los_reportes() {
        Ejecucion e = guardada(true);

        publicar().alTerminar(e);

        Ejecucion despues = ejecuciones.buscarPorUuid(e.getUuidPublico()).orElseThrow();
        assertTrue(despues.tieneReportes());
        assertEquals(e.getUuidPublico() + "/reporte-detallado.pdf", despues.getRutaReportePdf());
    }

    @Test
    void sin_smtp_el_correo_queda_no_configurado() {
        Ejecucion e = guardada(true);

        publicar().alTerminar(e);

        assertEquals(EstadoCorreo.NO_CONFIGURADO, ejecuciones.buscarPorUuid(e.getUuidPublico()).orElseThrow().getEstadoCorreo());
        assertTrue(enviados.isEmpty());
    }

    @Test
    void con_smtp_se_envian_los_dos_reportes_al_destinatario() {
        smtpConfigurado = true;
        Ejecucion e = guardada(true);

        publicar().alTerminar(e);

        Ejecucion despues = ejecuciones.buscarPorUuid(e.getUuidPublico()).orElseThrow();
        assertEquals(EstadoCorreo.ENVIADO, despues.getEstadoCorreo());
        assertNotNull(despues.getCorreoEnviadoEn());
        CorreoReporte correo = enviados.getFirst();
        assertEquals("qa@phishshield.bo", correo.destino().valor());
        assertTrue(correo.asunto().startsWith("Reporte de automatización – Smoke"));
        assertTrue(correo.cuerpo().contains("PASS: 1"));
        assertEquals(List.of("reporte-detallado.pdf", "reporte-resumen.html"),
                correo.adjuntos().stream().map(CorreoReporte.Adjunto::nombreArchivo).toList());
    }

    @Test
    void un_error_de_envio_queda_registrado_y_los_reportes_siguen() {
        smtpConfigurado = true;
        smtpRoto = true;
        Ejecucion e = guardada(true);

        publicar().alTerminar(e);

        Ejecucion despues = ejecuciones.buscarPorUuid(e.getUuidPublico()).orElseThrow();
        assertEquals(EstadoCorreo.ERROR, despues.getEstadoCorreo());
        assertTrue(despues.getErrorCorreo().contains("535"));
        assertTrue(despues.tieneReportes());
    }

    @Test
    void si_el_reporte_falla_no_se_propaga_el_error() {
        Ejecucion e = guardada(true);
        generadorRoto = true;

        assertDoesNotThrow(() -> publicar().alTerminar(e));
        assertFalse(ejecuciones.buscarPorUuid(e.getUuidPublico()).orElseThrow().tieneReportes());
    }

    @Test
    void se_descarga_el_reporte_ya_generado_sin_volver_a_generarlo() {
        Ejecucion e = guardada(true);
        publicar().alTerminar(e);
        ObtenerReporteUseCase obtener = new ObtenerReporteUseCase(ejecuciones, generador, evidencias);

        ArchivoEvidencia pdf = obtener.ejecutar(e.getUuidPublico(), FormatoReporte.PDF);
        ArchivoEvidencia html = obtener.ejecutar(e.getUuidPublico(), FormatoReporte.HTML);

        assertEquals("reporte-detallado.pdf", pdf.nombre());
        assertEquals("reporte-resumen.html", html.nombre());
        assertEquals(1, generados);
    }

    @Test
    void si_el_archivo_no_existe_se_genera_al_pedirlo() {
        Ejecucion e = guardada(true);
        ObtenerReporteUseCase obtener = new ObtenerReporteUseCase(ejecuciones, generador, evidencias);

        ArchivoEvidencia pdf = obtener.ejecutar(e.getUuidPublico(), FormatoReporte.PDF);

        assertEquals("reporte-detallado.pdf", pdf.nombre());
        assertEquals(1, generados);
        assertTrue(ejecuciones.buscarPorUuid(e.getUuidPublico()).orElseThrow().tieneReportes());
    }

    /**
     * DEF-005: la descarga lee la ejecucion ANTES de que la publicacion
     * guarde los reportes y el correo, y termina DESPUES. Antes guardaba la
     * copia vieja entera y el correo volvia a "pendiente".
     */
    @Test
    void descargar_justo_al_terminar_no_pisa_el_estado_del_correo() {
        Ejecucion e = guardada(true);
        EjecucionesEnMemoria conCarrera = new EjecucionesEnMemoria() {
            @Override
            public Optional<Ejecucion> buscarPorUuid(UUID uuid) {
                Optional<Ejecucion> copiaVieja = super.buscarPorUuid(uuid);   // sin reportes, correo pendiente
                new PublicarResultadosUseCase(this, generador, notificador,
                        Clock.fixed(AHORA.toInstant(), ZoneOffset.ofHours(-4)), ZoneId.of("America/La_Paz"))
                        .alTerminar(super.buscarPorUuid(uuid).orElseThrow());   // la publicacion termina ahora
                return copiaVieja;
            }
        };
        conCarrera.enBase.putAll(ejecuciones.enBase);
        assertEquals(EstadoCorreo.PENDIENTE, conCarrera.enBase.get(e.getUuidPublico()).getEstadoCorreo());

        new ObtenerReporteUseCase(conCarrera, generador, evidencias).ejecutar(e.getUuidPublico(), FormatoReporte.PDF);

        Ejecucion enLaBase = conCarrera.enBase.get(e.getUuidPublico());
        assertEquals(EstadoCorreo.NO_CONFIGURADO, enLaBase.getEstadoCorreo());
        assertTrue(enLaBase.tieneReportes());
    }

    @Test
    void mientras_la_ejecucion_esta_activa_no_hay_reporte() {
        Ejecucion e = guardada(false);
        ObtenerReporteUseCase obtener = new ObtenerReporteUseCase(ejecuciones, generador, evidencias);

        assertThrows(ReporteNoDisponibleException.class,
                () -> obtener.ejecutar(e.getUuidPublico(), FormatoReporte.PDF));
        assertEquals(0, generados);
    }

    @Test
    void solo_se_entregan_capturas_png_de_la_misma_ejecucion() {
        UUID id = UUID.randomUUID();
        disco.put(id + "/capturas/TC-SMK-005-01-login.png", new byte[]{1});
        disco.put(id + "/reporte-detallado.pdf", new byte[]{2});
        ObtenerEvidenciaUseCase obtener = new ObtenerEvidenciaUseCase(evidencias);

        assertEquals(1, obtener.ejecutar(id, id + "/capturas/TC-SMK-005-01-login.png").contenido().length);
        assertThrows(EvidenciaNoEncontradaException.class,
                () -> obtener.ejecutar(id, id + "/reporte-detallado.pdf"), "No es una captura");
        assertThrows(EvidenciaNoEncontradaException.class,
                () -> obtener.ejecutar(UUID.randomUUID(), id + "/capturas/TC-SMK-005-01-login.png"), "Otra ejecución");
        assertThrows(EvidenciaNoEncontradaException.class,
                () -> obtener.ejecutar(id, id + "/capturas/../../otra/x.png"), "Sale de la carpeta");
        assertThrows(EvidenciaNoEncontradaException.class,
                () -> obtener.ejecutar(id, id + "/capturas/no-existe.png"));
    }

}

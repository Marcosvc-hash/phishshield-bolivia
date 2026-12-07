package bo.phishshield.qa.pruebas.application;

import bo.phishshield.qa.pruebas.domain.model.ArchivoEvidencia;
import bo.phishshield.qa.pruebas.domain.model.ArchivosReporte;
import bo.phishshield.qa.pruebas.domain.model.Ejecucion;
import bo.phishshield.qa.pruebas.domain.model.EjecucionNoEncontradaException;
import bo.phishshield.qa.pruebas.domain.model.FormatoReporte;
import bo.phishshield.qa.pruebas.domain.model.ReporteNoDisponibleException;
import bo.phishshield.qa.pruebas.domain.port.out.EjecucionRepositoryPort;
import bo.phishshield.qa.pruebas.domain.port.out.EvidenciasPort;
import bo.phishshield.qa.pruebas.domain.port.out.GeneradorReportePort;

import java.util.Optional;
import java.util.UUID;

/**
 * Caso de uso: descargar el reporte PDF o HTML de una ejecucion terminada.
 * Si el archivo no existe (fallo al generarlo o se borro la carpeta), se
 * vuelve a generar en ese momento. Requiere sesion (SeguridadConfig).
 *
 * DEF-005: la ejecucion pasa a FINALIZADA antes de que PublicarResultados
 * termine de generar los reportes y guardar el estado del correo. Si la
 * descarga llegaba en ese intervalo, leia la ejecucion con el correo en
 * "pendiente", generaba los reportes y guardaba la ejecucion ENTERA,
 * pisando el estado que la publicacion guardaba un instante despues. Ahora
 * solo se guardan las rutas de los reportes (registrarReportes).
 */
public class ObtenerReporteUseCase {

    private final EjecucionRepositoryPort ejecuciones;
    private final GeneradorReportePort generador;
    private final EvidenciasPort evidencias;

    public ObtenerReporteUseCase(EjecucionRepositoryPort ejecuciones, GeneradorReportePort generador,
                                 EvidenciasPort evidencias) {
        this.ejecuciones = ejecuciones;
        this.generador = generador;
        this.evidencias = evidencias;
    }

    public ArchivoEvidencia ejecutar(UUID id, FormatoReporte formato) {

        Ejecucion ejecucion = ejecuciones.buscarPorUuid(id)
                .orElseThrow(() -> new EjecucionNoEncontradaException(id));
        if (ejecucion.getEstado().estaActiva()) {
            throw new ReporteNoDisponibleException(
                    "La ejecución todavía no terminó: los reportes se generan al final");
        }

        Optional<ArchivoEvidencia> archivo = Optional.ofNullable(ruta(ejecucion, formato))
                .flatMap(evidencias::leer);
        if (archivo.isPresent()) {
            return archivo.get();
        }

        ArchivosReporte nuevos = generador.generar(ejecucion);
        ejecucion.registrarReportes(nuevos);
        ejecuciones.registrarReportes(id, nuevos);
        return evidencias.leer(ruta(ejecucion, formato))
                .orElseThrow(() -> new ReporteNoDisponibleException("No se pudo generar el reporte"));
    }

    private static String ruta(Ejecucion ejecucion, FormatoReporte formato) {
        return formato == FormatoReporte.PDF ? ejecucion.getRutaReportePdf() : ejecucion.getRutaReporteHtml();
    }
}

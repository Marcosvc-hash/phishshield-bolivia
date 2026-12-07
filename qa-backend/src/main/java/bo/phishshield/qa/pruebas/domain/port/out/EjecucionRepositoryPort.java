package bo.phishshield.qa.pruebas.domain.port.out;

import bo.phishshield.qa.pruebas.domain.model.ArchivosReporte;
import bo.phishshield.qa.pruebas.domain.model.Ejecucion;
import bo.phishshield.qa.pruebas.domain.model.FilaEjecucion;
import bo.phishshield.qa.shared.domain.model.Pagina;
import bo.phishshield.qa.shared.domain.model.SolicitudPagina;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Guarda y lee las ejecuciones con sus resultados, pasos y metricas. */
public interface EjecucionRepositoryPort {

    /** Inserta si no tiene id; si lo tiene, actualiza la ejecucion y sus resultados. */
    Ejecucion guardar(Ejecucion ejecucion);

    Optional<Ejecucion> buscarPorUuid(UUID uuidPublico);

    /** Historial, de la mas reciente a la mas antigua. */
    Pagina<FilaEjecucion> listar(SolicitudPagina solicitud);

    /** La ejecucion pendiente o en curso, si hay una (como maximo hay una: uq_qa_ejec_activa). */
    Optional<UUID> buscarActiva();

    /**
     * Ejecuciones que siguen pendientes o en curso. Al arrancar el backend,
     * cualquiera que aparezca aqui quedo interrumpida por un reinicio.
     */
    List<Ejecucion> listarActivas();

    /**
     * Ultimo recurso cuando no se pudo guardar el final de una ejecucion: la
     * deja FALLIDA con el motivo, sin tocar sus casos, para que no quede activa
     * y bloquee a las siguientes. Solo actua si sigue pendiente o en curso.
     *
     * @return true si la marco
     */
    boolean marcarFallida(UUID uuidPublico, String motivo, OffsetDateTime fin);

    /**
     * Guarda SOLO las rutas de los reportes (ruta_reporte_pdf y
     * ruta_reporte_html), sin tocar el resto de la ejecucion. Lo usa la
     * descarga de un reporte que hubo que generar en el momento: si guardara
     * la ejecucion entera, podria pisar el estado del correo que la
     * publicacion acababa de guardar (DEF-005).
     *
     * @return true si encontro la ejecucion
     */
    boolean registrarReportes(UUID uuidPublico, ArchivosReporte archivos);
}

package bo.phishshield.qa.pruebas.application;

import bo.phishshield.qa.pruebas.domain.model.FilaEjecucion;
import bo.phishshield.qa.pruebas.domain.port.out.EjecucionRepositoryPort;
import bo.phishshield.qa.shared.domain.model.Pagina;
import bo.phishshield.qa.shared.domain.model.SolicitudPagina;

/** Caso de uso: historial de ejecuciones, de la mas reciente a la mas antigua. Requiere sesion. */
public class ListarEjecucionesUseCase {

    private final EjecucionRepositoryPort ejecuciones;

    public ListarEjecucionesUseCase(EjecucionRepositoryPort ejecuciones) {
        this.ejecuciones = ejecuciones;
    }

    public Pagina<FilaEjecucion> ejecutar(SolicitudPagina pagina) {
        return ejecuciones.listar(pagina);
    }
}

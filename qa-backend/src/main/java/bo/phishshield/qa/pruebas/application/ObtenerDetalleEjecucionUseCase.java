package bo.phishshield.qa.pruebas.application;

import bo.phishshield.qa.pruebas.domain.model.Ejecucion;
import bo.phishshield.qa.pruebas.domain.model.EjecucionNoEncontradaException;
import bo.phishshield.qa.pruebas.domain.port.out.EjecucionRepositoryPort;

import java.util.UUID;

/** Caso de uso: una ejecucion con sus casos, pasos y metricas. Requiere sesion. */
public class ObtenerDetalleEjecucionUseCase {

    private final EjecucionRepositoryPort ejecuciones;

    public ObtenerDetalleEjecucionUseCase(EjecucionRepositoryPort ejecuciones) {
        this.ejecuciones = ejecuciones;
    }

    public Ejecucion ejecutar(UUID id) {
        return ejecuciones.buscarPorUuid(id).orElseThrow(() -> new EjecucionNoEncontradaException(id));
    }
}

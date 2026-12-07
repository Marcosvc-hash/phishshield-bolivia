package bo.phishshield.backend.analisis.domain.port.out;

import bo.phishshield.backend.analisis.domain.model.Alerta;
import bo.phishshield.backend.analisis.domain.model.Analisis;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Puerto de salida: persistencia de analisis.
 * Guardar un analisis implica escribir tambien sus indicadores;
 * el adaptador se encarga de que sea una sola transaccion.
 */
public interface AnalisisRepositoryPort {

    Analisis guardar(Analisis analisis);

    /**
     * Guarda un analisis nuevo junto con su alerta, en la misma transaccion:
     * si falla la alerta, tampoco queda el analisis.
     */
    Analisis guardarConAlerta(Analisis analisis, Alerta alerta);

    /** Busca el analisis mas reciente del mismo contenido, para no recalcular. */
    Optional<Analisis> buscarPorHash(String contenidoHash);

    /**
     * El analisis mas reciente del mismo contenido pedido por este solicitante
     * (mismo usuario y misma empresa; null y null es el visitante anonimo).
     */
    Optional<Analisis> buscarPorHashDe(String contenidoHash, Long idUsuario, Long idEmpresa);

    Optional<Analisis> buscarPorUuid(UUID uuidPublico);

    List<Analisis> listarUltimos(int limite);
}
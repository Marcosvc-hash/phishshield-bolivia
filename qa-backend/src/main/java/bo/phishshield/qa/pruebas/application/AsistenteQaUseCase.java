package bo.phishshield.qa.pruebas.application;

import bo.phishshield.qa.pruebas.domain.model.AnalisisFallo;
import bo.phishshield.qa.pruebas.domain.model.AsistenteNoDisponibleException;
import bo.phishshield.qa.pruebas.domain.model.CapacidadesQa;
import bo.phishshield.qa.pruebas.domain.model.ContextoFallo;
import bo.phishshield.qa.pruebas.domain.model.Ejecucion;
import bo.phishshield.qa.pruebas.domain.model.EjecucionNoEncontradaException;
import bo.phishshield.qa.pruebas.domain.model.EstadoCaso;
import bo.phishshield.qa.pruebas.domain.model.ResultadoCaso;
import bo.phishshield.qa.pruebas.domain.model.SeleccionInvalidaException;
import bo.phishshield.qa.pruebas.domain.port.out.AsistenteIAPort;
import bo.phishshield.qa.pruebas.domain.port.out.EjecucionRepositoryPort;
import bo.phishshield.qa.pruebas.domain.port.out.NotificadorCorreoPort;

import java.util.Locale;
import java.util.UUID;

/**
 * Casos de uso del asistente de IA (opcional) y de las capacidades del
 * Centro de Pruebas. El asistente solo explica: el estado de cada caso lo
 * decidio la prueba y no se modifica. Requiere sesion (SeguridadConfig).
 */
public class AsistenteQaUseCase {

    private final EjecucionRepositoryPort ejecuciones;
    private final AsistenteIAPort asistente;
    private final NotificadorCorreoPort correo;

    public AsistenteQaUseCase(EjecucionRepositoryPort ejecuciones, AsistenteIAPort asistente,
                              NotificadorCorreoPort correo) {
        this.ejecuciones = ejecuciones;
        this.asistente = asistente;
        this.correo = correo;
    }

    public CapacidadesQa capacidades() {
        return new CapacidadesQa(correo.estaConfigurado(), asistente.estaDisponible());
    }

    /** Causa probable de un caso en FAIL, con la evidencia que la respalda. */
    public AnalisisFallo analizarFallo(UUID idEjecucion, String codigo) {
        exigirDisponible();
        Ejecucion ejecucion = buscar(idEjecucion);
        String buscado = codigo == null ? "" : codigo.strip().toUpperCase(Locale.ROOT);
        ResultadoCaso resultado = ejecucion.getResultados().stream()
                .filter(r -> r.getCodigo().equals(buscado))
                .findFirst()
                .orElseThrow(() -> new SeleccionInvalidaException("El caso " + buscado + " no forma parte de esta ejecución"));
        if (resultado.getEstado() != EstadoCaso.FAIL) {
            throw new SeleccionInvalidaException("El asistente solo analiza casos en FAIL (" + buscado + " está en "
                    + resultado.getEstado().name() + ")");
        }
        return asistente.analizarFallo(ContextoFallo.de(resultado))
                .orElseThrow(() -> new AsistenteNoDisponibleException("El asistente de IA no respondió; intente de nuevo más tarde"));
    }

    /** Resumen ejecutivo de una ejecucion terminada. */
    public String resumir(UUID idEjecucion) {
        exigirDisponible();
        Ejecucion ejecucion = buscar(idEjecucion);
        if (ejecucion.getEstado().estaActiva()) {
            throw new SeleccionInvalidaException("La ejecución todavía no terminó");
        }
        return asistente.resumirEjecucion(ejecucion)
                .orElseThrow(() -> new AsistenteNoDisponibleException("El asistente de IA no respondió; intente de nuevo más tarde"));
    }

    private void exigirDisponible() {
        if (!asistente.estaDisponible()) {
            throw new AsistenteNoDisponibleException(
                    "El asistente de IA no está configurado (falta ANTHROPIC_API_KEY, o QA_IA_API_URL y "
                            + "QA_IA_MODELO con QA_IA_PROVEEDOR=openai)");
        }
    }

    private Ejecucion buscar(UUID id) {
        return ejecuciones.buscarPorUuid(id).orElseThrow(() -> new EjecucionNoEncontradaException(id));
    }
}

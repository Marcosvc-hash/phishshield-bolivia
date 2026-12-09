package bo.phishshield.qa.pruebas.infrastructure.ia;

import bo.phishshield.qa.pruebas.domain.model.AnalisisFallo;
import bo.phishshield.qa.pruebas.domain.model.ContextoFallo;
import bo.phishshield.qa.pruebas.domain.model.Ejecucion;
import bo.phishshield.qa.pruebas.domain.port.out.AsistenteIAPort;

import java.util.Optional;

/**
 * Asistente apagado: se usa cuando QA_IA_PROVEEDOR tiene un valor que no se
 * conoce. Nunca esta disponible y nunca llama a ninguna API, asi qa-backend
 * arranca igual y la pantalla oculta las funciones de IA.
 */
public class AsistenteApagadoAdapter implements AsistenteIAPort {

    @Override
    public boolean estaDisponible() {
        return false;
    }

    @Override
    public Optional<AnalisisFallo> analizarFallo(ContextoFallo contexto) {
        return Optional.empty();
    }

    @Override
    public Optional<String> resumirEjecucion(Ejecucion ejecucion) {
        return Optional.empty();
    }
}

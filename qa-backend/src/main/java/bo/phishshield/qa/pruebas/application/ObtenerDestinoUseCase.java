package bo.phishshield.qa.pruebas.application;

import bo.phishshield.qa.pruebas.domain.model.DestinoPruebas;

/**
 * Caso de uso: a que PhishShield apuntan las pruebas y si esta permitido.
 * La pantalla lo muestra antes de cada ejecucion. Requiere sesion.
 */
public class ObtenerDestinoUseCase {

    private final DestinoPruebas destino;

    public ObtenerDestinoUseCase(DestinoPruebas destino) {
        this.destino = destino;
    }

    public DestinoPruebas ejecutar() {
        return destino;
    }
}

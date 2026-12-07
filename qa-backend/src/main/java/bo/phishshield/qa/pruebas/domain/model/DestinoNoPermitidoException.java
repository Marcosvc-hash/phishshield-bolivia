package bo.phishshield.qa.pruebas.domain.model;

/** QA_BASE_URL o QA_FRONTEND_URL no estan en QA_URLS_PERMITIDAS (ver DestinoPruebas). */
public class DestinoNoPermitidoException extends RuntimeException {

    public DestinoNoPermitidoException(String mensaje) {
        super(mensaje);
    }
}

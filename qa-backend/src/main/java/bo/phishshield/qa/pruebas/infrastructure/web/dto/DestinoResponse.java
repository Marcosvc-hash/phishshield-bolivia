package bo.phishshield.qa.pruebas.infrastructure.web.dto;

import bo.phishshield.qa.pruebas.domain.model.DestinoPruebas;

/**
 * Lo que la pantalla muestra antes de ejecutar: a que backend y frontend de
 * PhishShield se va a apuntar y, si no esta permitido, por que.
 */
public record DestinoResponse(String baseUrl, String frontendUrl, boolean permitido, String motivo) {

    public static DestinoResponse desde(DestinoPruebas destino) {
        return new DestinoResponse(destino.baseUrl(), destino.frontendUrl(), destino.permitido(),
                destino.motivoBloqueo());
    }
}

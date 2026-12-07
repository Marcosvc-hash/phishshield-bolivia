package bo.phishshield.backend.usuario.domain.model;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * La cuenta esta bloqueada temporalmente por demasiados intentos fallidos (S3).
 * Se responde 423 (Locked) con la hora en que se puede volver a intentar.
 */
public class CuentaBloqueadaException extends RuntimeException {

    private static final ZoneId BOLIVIA = ZoneId.of("America/La_Paz");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final OffsetDateTime hasta;

    public CuentaBloqueadaException(OffsetDateTime hasta) {
        super("Demasiados intentos fallidos: la cuenta quedó bloqueada por "
                + Usuario.DURACION_BLOQUEO.toMinutes() + " minutos. Vuelva a intentarlo después de las "
                + hasta.atZoneSameInstant(BOLIVIA).format(HORA) + " (hora de Bolivia).");
        this.hasta = hasta;
    }

    public OffsetDateTime getHasta() {
        return hasta;
    }
}

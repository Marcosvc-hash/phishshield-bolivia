package bo.phishshield.qa.shared.infrastructure.web.dto;

import java.time.OffsetDateTime;
import java.time.ZoneId;

/**
 * La base devuelve las fechas en UTC; la API las entrega con la hora de
 * Bolivia (-04:00) para que el frontend las muestre tal cual.
 * (En PhishShield la zona vive en RangoFechas; aqui basta la constante.)
 */
public final class FechasLocales {

    public static final ZoneId ZONA = ZoneId.of("America/La_Paz");

    private FechasLocales() {
        // clase de utilidad: no se instancia
    }

    public static OffsetDateTime enZonaLocal(OffsetDateTime fecha) {
        return fecha == null ? null : fecha.atZoneSameInstant(ZONA).toOffsetDateTime();
    }
}

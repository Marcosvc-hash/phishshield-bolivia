package bo.phishshield.qa.auth.domain.model;

import java.time.OffsetDateTime;

/** JWT de acceso emitido al iniciar sesion y el momento en que vence. */
public record TokenAcceso(String valor, OffsetDateTime venceEn) {

    @Override
    public String toString() {
        return "TokenAcceso[valor=***, venceEn=" + venceEn + "]";
    }
}

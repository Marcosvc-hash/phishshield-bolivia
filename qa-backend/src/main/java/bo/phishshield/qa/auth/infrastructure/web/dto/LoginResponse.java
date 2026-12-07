package bo.phishshield.qa.auth.infrastructure.web.dto;

import java.time.OffsetDateTime;

/** Lo que recibe la pantalla de login: el JWT, cuando vence y a nombre de quien. */
public record LoginResponse(String tokenAcceso, OffsetDateTime venceEn, String usuario) {

    @Override
    public String toString() {
        return "LoginResponse[tokenAcceso=***, venceEn=" + venceEn + ", usuario=" + usuario + "]";
    }
}

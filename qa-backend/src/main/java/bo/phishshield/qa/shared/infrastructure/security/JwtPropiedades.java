package bo.phishshield.qa.shared.infrastructure.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Lee el bloque tqa.jwt de application.yaml.
 *
 * @param secreto        clave HMAC; viene de la variable de entorno QA_JWT_SECRET
 *                       (distinta de la JWT_SECRET de PhishShield)
 * @param duracionAcceso vida del JWT. No hay token de refresco: al vencer, la
 *                       pantalla vuelve al login (las ejecuciones siguen corriendo)
 */
@ConfigurationProperties(prefix = "tqa.jwt")
public record JwtPropiedades(String secreto, Duration duracionAcceso) {

    /** HS256 exige una clave de al menos 256 bits (32 bytes). */
    public static final int BYTES_MINIMOS_SECRETO = 32;

    public JwtPropiedades {
        if (secreto == null || secreto.getBytes(StandardCharsets.UTF_8).length < BYTES_MINIMOS_SECRETO) {
            throw new IllegalStateException(
                    "Falta la variable de entorno QA_JWT_SECRET o tiene menos de "
                            + BYTES_MINIMOS_SECRETO + " caracteres");
        }
        if (duracionAcceso == null) {
            duracionAcceso = Duration.ofHours(2);
        }
    }

    @Override
    public String toString() {
        return "JwtPropiedades[secreto=***, duracionAcceso=" + duracionAcceso + "]";
    }
}

package bo.phishshield.backend.shared.infrastructure.security;

import bo.phishshield.backend.shared.infrastructure.web.dto.ErrorResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.time.Clock;
import java.util.Optional;

/**
 * Limite de peticiones por IP para las rutas publicas que se pueden abusar
 * (S3): POST /api/auth/login, POST /api/auth/registro y POST /api/analisis
 * sin token. Por defecto 20 por minuto por IP y por ruta; pasado el limite
 * responde 429 con Retry-After.
 *
 * El analisis con sesion no se limita: queda a nombre de un usuario y el
 * bloqueo de cuentas ya frena el abuso de credenciales.
 *
 * Se usa getRemoteAddr(), no X-Forwarded-For: sin un proxy de confianza
 * delante, esa cabecera la escribe el propio cliente y permitiria saltarse
 * el limite cambiandola en cada peticion.
 *
 * Corre despues de la cadena de Spring Security (orden por defecto), asi la
 * respuesta 429 ya lleva las cabeceras CORS y el frontend puede leerla.
 */
@Component
public class LimitePeticionesFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(LimitePeticionesFilter.class);

    private final LimitadorPeticiones limitador;
    private final JsonMapper json;

    public LimitePeticionesFilter(
            @Value("${phishshield.limite-peticiones.por-minuto:20}") int porMinuto,
            JsonMapper json) {
        this.limitador = new LimitadorPeticiones(porMinuto, Clock.systemUTC());
        this.json = json;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest peticion, HttpServletResponse respuesta,
                                    FilterChain cadena) throws ServletException, IOException {
        Optional<String> grupo = grupoLimitado(peticion);
        if (grupo.isPresent()) {
            LimitadorPeticiones.Decision d = limitador.intentar(grupo.get() + ":" + peticion.getRemoteAddr());
            if (!d.permitida()) {
                log.warn("Limite de {} peticiones por minuto superado en {} desde {}",
                        limitador.getMaximoPorVentana(), grupo.get(), peticion.getRemoteAddr());
                rechazar(peticion, respuesta, d.segundosParaReintentar());
                return;
            }
        }
        cadena.doFilter(peticion, respuesta);
    }

    /** "login", "registro" o "analisis" si la peticion cuenta para el limite. */
    static Optional<String> grupoLimitado(HttpServletRequest peticion) {
        if (!"POST".equalsIgnoreCase(peticion.getMethod())) {
            return Optional.empty();
        }
        String ruta = peticion.getRequestURI();
        return switch (ruta) {
            case "/api/auth/login" -> Optional.of("login");
            case "/api/auth/registro" -> Optional.of("registro");
            case "/api/analisis" -> sinToken(peticion) ? Optional.of("analisis") : Optional.empty();
            default -> Optional.empty();
        };
    }

    private static boolean sinToken(HttpServletRequest peticion) {
        String autorizacion = peticion.getHeader(HttpHeaders.AUTHORIZATION);
        return autorizacion == null || !autorizacion.regionMatches(true, 0, "Bearer ", 0, 7);
    }

    private void rechazar(HttpServletRequest peticion, HttpServletResponse respuesta,
                          long segundos) throws IOException {
        HttpStatus estado = HttpStatus.TOO_MANY_REQUESTS;
        respuesta.setStatus(estado.value());
        respuesta.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(segundos));
        respuesta.setContentType(MediaType.APPLICATION_JSON_VALUE);
        respuesta.setCharacterEncoding("UTF-8");
        json.writeValue(respuesta.getOutputStream(), ErrorResponse.simple(
                estado.value(), estado.getReasonPhrase(),
                "Demasiadas peticiones desde su conexión. Espere " + segundos
                        + " segundos e intente de nuevo.",
                peticion.getRequestURI()));
    }
}

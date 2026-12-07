package bo.phishshield.backend.shared.infrastructure.security;

import java.time.Clock;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Cuenta peticiones por clave (por ejemplo "login:127.0.0.1") en ventanas
 * fijas de un minuto, en memoria y sin dependencias. Si la clave pasa el
 * limite dentro de su ventana, se rechaza hasta que empiece la siguiente.
 *
 * Es deliberadamente simple: vive en un solo proceso (con varias instancias
 * del backend habria que llevarlo a algo compartido, como Redis) y una
 * rafaga justo en el borde de dos ventanas puede llegar al doble del limite.
 * Para frenar fuerza bruta y abuso desde una IP alcanza.
 */
public class LimitadorPeticiones {

    static final Duration VENTANA = Duration.ofMinutes(1);
    /** Cada cuantas peticiones se limpian las ventanas vencidas, para que el mapa no crezca sin fin. */
    private static final int LIMPIAR_CADA = 1_000;

    /** Si la peticion se permite y, si no, cuantos segundos faltan para la siguiente ventana. */
    public record Decision(boolean permitida, long segundosParaReintentar) {
    }

    private record Ventana(long inicioMs, int conteo) {
    }

    private final int maximoPorVentana;
    private final Clock reloj;
    private final ConcurrentMap<String, Ventana> ventanas = new ConcurrentHashMap<>();
    private int desdeUltimaLimpieza;

    public LimitadorPeticiones(int maximoPorVentana, Clock reloj) {
        if (maximoPorVentana < 1) {
            throw new IllegalArgumentException("El limite debe ser al menos 1 por minuto");
        }
        this.maximoPorVentana = maximoPorVentana;
        this.reloj = reloj;
    }

    public Decision intentar(String clave) {
        long ahora = reloj.millis();
        limpiarDeVezEnCuando(ahora);
        // compute es atomico por clave: dos hilos con la misma IP no se pisan el conteo
        Ventana v = ventanas.compute(clave, (k, actual) ->
                actual == null || ahora - actual.inicioMs() >= VENTANA.toMillis()
                        ? new Ventana(ahora, 1)
                        : new Ventana(actual.inicioMs(), actual.conteo() + 1));
        if (v.conteo() <= maximoPorVentana) {
            return new Decision(true, 0);
        }
        long restanteMs = VENTANA.toMillis() - (ahora - v.inicioMs());
        return new Decision(false, Math.max(1, (restanteMs + 999) / 1000));
    }

    public int getMaximoPorVentana() {
        return maximoPorVentana;
    }

    int ventanasEnMemoria() {
        return ventanas.size();
    }

    private synchronized void limpiarDeVezEnCuando(long ahora) {
        if (++desdeUltimaLimpieza < LIMPIAR_CADA) {
            return;
        }
        desdeUltimaLimpieza = 0;
        ventanas.values().removeIf(v -> ahora - v.inicioMs() >= VENTANA.toMillis());
    }
}

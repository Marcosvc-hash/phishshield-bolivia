package bo.phishshield.backend.analisis.domain.service;

import bo.phishshield.backend.analisis.domain.model.Indicador;
import bo.phishshield.backend.analisis.domain.model.PrediccionIa;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;

/**
 * IA_MODELO_URL: convierte la prediccion del modelo de IA en un indicador.
 *
 * Solo aporta si la probabilidad alcanza el umbral del propio modelo; por
 * debajo, la IA no suma nada (no resta: un modelo no puede "limpiar" lo que
 * encontraron las reglas). El aporte es proporcional a la confianza:
 * probabilidad x peso, con el peso leido de reglas_deteccion.
 *
 * Confianza muy alta: desde una probabilidad de 0,90 el aporte es como minimo
 * el umbral de "sospechoso" (40). Con peso 40, una probabilidad de 0,98 sola
 * sumaba 39,2 y el sitio salia "seguro" aunque el modelo estuviera casi
 * seguro. Se eligio este piso en lugar de subir el peso a 45 o 50 porque solo
 * actua cuando el modelo esta muy seguro: con peso 50, un sitio legitimo no
 * verificado con probabilidad 0,63 y /login ya daba sospechoso
 * (ver ia/datos_evaluacion/puntajes_peso_ia.md).
 */
public final class IndicadorIa {

    public static final String CODIGO = "IA_MODELO_URL";

    static final BigDecimal PROBABILIDAD_MUY_ALTA = new BigDecimal("0.90");
    static final BigDecimal APORTE_MINIMO_MUY_ALTA = new BigDecimal("40.00");

    private static final int MAX_SENALES = 3;
    private static final int LARGO_MAXIMO = 255;   // analisis_indicadores.valor es VARCHAR(255)

    private IndicadorIa() {
    }

    public static Optional<Indicador> desde(PrediccionIa prediccion, BigDecimal peso) {
        if (!prediccion.superaUmbral()) {
            return Optional.empty();
        }
        BigDecimal pesoEfectivo = peso == null ? BigDecimal.ZERO : peso;
        BigDecimal aporte = prediccion.probabilidad()
                .multiply(pesoEfectivo)
                .setScale(2, RoundingMode.HALF_UP);
        // Sin peso (regla desactivada en la base) no hay piso: la IA no aporta.
        if (pesoEfectivo.signum() > 0 && prediccion.probabilidad().compareTo(PROBABILIDAD_MUY_ALTA) >= 0) {
            aporte = aporte.max(APORTE_MINIMO_MUY_ALTA);
        }
        return Optional.of(new Indicador(CODIGO, evidencia(prediccion), aporte));
    }

    /**
     * "Modelo de IA 1.0.0: 97% de probabilidad de phishing. Señales: a; b; c".
     * Si no entra en 255 caracteres, se quitan senales desde la mas debil.
     */
    static String evidencia(PrediccionIa p) {
        int porcentaje = p.probabilidad().movePointRight(2).setScale(0, RoundingMode.HALF_UP).intValue();
        String base = "Modelo de IA " + p.version() + ": " + porcentaje + "% de probabilidad de phishing";

        List<String> senales = p.senales().stream().limit(MAX_SENALES).toList();
        for (int n = senales.size(); n > 0; n--) {
            String texto = base + ". Señales: " + String.join("; ", senales.subList(0, n));
            if (texto.length() <= LARGO_MAXIMO) {
                return texto;
            }
        }
        return base;
    }
}

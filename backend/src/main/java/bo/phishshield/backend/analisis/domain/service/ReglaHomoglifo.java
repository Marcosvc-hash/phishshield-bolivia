package bo.phishshield.backend.analisis.domain.service;

import bo.phishshield.backend.analisis.domain.model.UrlAnalizada;

import java.util.Map;
import java.util.Optional;

/**
 * URL_HOMOGLIFO: el dominio tiene letras que no son del alfabeto latino.
 *
 * "bnЬ.com.bo" lleva una Ь cirilica que a simple vista es una b; el navegador
 * abre en realidad xn--bn-nnc.com.bo, que puede ser de cualquiera. Las letras
 * latinas con tilde o la ñ (niño.bo) son latinas y no cuentan: el espanol las
 * usa de verdad. Cuentan las de otros alfabetos (cirilico, griego...) y los
 * simbolos que parecen letras.
 */
public class ReglaHomoglifo implements ReglaUrl {

    /** Letras de otros alfabetos que se confunden con latinas, para explicar que "se lee". */
    private static final Map<Integer, Character> PARECIDAS = Map.ofEntries(
            Map.entry(0x0430, 'a'), Map.entry(0x0435, 'e'), Map.entry(0x043E, 'o'),
            Map.entry(0x0440, 'p'), Map.entry(0x0441, 'c'), Map.entry(0x0443, 'y'),
            Map.entry(0x0445, 'x'), Map.entry(0x044C, 'b'), Map.entry(0x0456, 'i'),
            Map.entry(0x0458, 'j'), Map.entry(0x0455, 's'), Map.entry(0x04BB, 'h'),
            Map.entry(0x0501, 'd'), Map.entry(0x043A, 'k'), Map.entry(0x043C, 'm'),
            Map.entry(0x0442, 't'), Map.entry(0x0432, 'b'), Map.entry(0x043D, 'h'),
            Map.entry(0x03BF, 'o'), Map.entry(0x03B1, 'a'), Map.entry(0x03BD, 'v'),
            Map.entry(0x03C1, 'p'), Map.entry(0x03B9, 'i'), Map.entry(0x03BA, 'k')
    );

    @Override
    public String codigo() {
        return "URL_HOMOGLIFO";
    }

    @Override
    public Optional<String> evaluar(UrlAnalizada url) {
        String unicode = url.getHostUnicode();
        if (unicode.codePoints().allMatch(ReglaHomoglifo::esLatinaOAscii)) {
            return Optional.empty();
        }
        StringBuilder lectura = new StringBuilder();
        boolean todasConocidas = true;
        for (int c : unicode.codePoints().toArray()) {
            if (esLatinaOAscii(c)) {
                lectura.appendCodePoint(c);
            } else if (PARECIDAS.containsKey(c)) {
                lectura.append(PARECIDAS.get(c));
            } else {
                todasConocidas = false;
                lectura.append('?');
            }
        }
        String detalle = todasConocidas
                ? ", que se lee como " + lectura
                : "";
        return Optional.of("El dominio " + unicode + " usa caracteres de otro alfabeto" + detalle
                + "; el navegador abre en realidad " + url.getHost());
    }

    private static boolean esLatinaOAscii(int c) {
        return c < 128 || Character.UnicodeScript.of(c) == Character.UnicodeScript.LATIN;
    }
}

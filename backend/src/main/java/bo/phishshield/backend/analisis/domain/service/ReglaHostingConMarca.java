package bo.phishshield.backend.analisis.domain.service;

import bo.phishshield.backend.analisis.domain.model.DominioOficial;
import bo.phishshield.backend.analisis.domain.model.UrlAnalizada;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * URL_HOSTING_MARCA: pagina en un hosting gratuito que usa la marca o el
 * dominio de una entidad del catalogo.
 *
 * bancounion.netlify.app, tigo-money-premio.blogspot.com o
 * sites.google.com/view/bnb-bancaonline: ningun banco boliviano publica su
 * banca en un hosting gratuito, y montar ahi un clon cuesta minutos y no deja
 * rastro. El modelo de IA no lo ve bien (el dominio de Netlify o Google es
 * "bueno"), y typosquatting no mira la ruta.
 *
 * Se busca la marca en lo que controla quien publico: el host sin el sufijo
 * del hosting y la ruta. La query no cuenta (cualquiera puede agregar ?bnb).
 */
public class ReglaHostingConMarca implements ReglaUrl {

    private static final int LONGITUD_MINIMA_MARCA = 3;
    /**
     * Desde este largo, la marca cuenta tambien dentro de una palabra
     * (bancounionbo). Con menos, "entel" apareceria dentro de "clientela".
     */
    private static final int LONGITUD_MARCA_CONTENIDA = 8;
    private static final Pattern SEPARADORES = Pattern.compile("[^a-z0-9]+");

    private final List<DominioOficial> oficiales;
    private final Set<String> listaBlanca;

    public ReglaHostingConMarca(List<DominioOficial> oficiales, Set<String> listaBlanca) {
        this.oficiales = List.copyOf(oficiales);
        this.listaBlanca = Set.copyOf(listaBlanca);
    }

    @Override
    public String codigo() {
        return "URL_HOSTING_MARCA";
    }

    @Override
    public Optional<String> evaluar(UrlAnalizada url) {
        Optional<String> hosting = url.getHostingGratuito();
        if (hosting.isEmpty() || listaBlanca.contains(url.getDominioRegistrable())) {
            return Optional.empty();
        }
        String propio = parteDelAutor(url.getHost(), hosting.get());
        String texto = (propio + " " + url.getRuta()).toLowerCase(Locale.ROOT);
        List<String> palabras = List.of(SEPARADORES.split(texto));

        for (DominioOficial oficial : oficiales) {
            String marca = marcaDe(oficial.dominio());
            boolean usaDominio = texto.contains(oficial.dominio());
            boolean usaMarca = marca.length() >= LONGITUD_MINIMA_MARCA
                    && palabras.stream().anyMatch(p -> p.equals(marca)
                    || (marca.length() >= LONGITUD_MARCA_CONTENIDA && p.contains(marca)));
            if (usaDominio || usaMarca) {
                return Optional.of("Página en un hosting gratuito (" + hosting.get()
                        + ") que usa " + (usaDominio ? "el dominio '" + oficial.dominio() + "'" : "la marca '" + marca + "'")
                        + " de " + oficial.entidad());
            }
        }
        return Optional.empty();
    }

    /** "tigo-premio.blogspot.com" con hosting "blogspot.com" devuelve "tigo-premio". */
    private static String parteDelAutor(String host, String hosting) {
        if (host.equals(hosting)) {
            return "";
        }
        return host.substring(0, host.length() - hosting.length() - 1);
    }

    /** "bnb.com.bo" devuelve "bnb"; "impuestos.gob.bo" devuelve "impuestos". */
    private static String marcaDe(String dominio) {
        int primerPunto = dominio.indexOf('.');
        return primerPunto < 0 ? dominio : dominio.substring(0, primerPunto);
    }
}

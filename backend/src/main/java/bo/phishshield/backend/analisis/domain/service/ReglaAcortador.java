package bo.phishshield.backend.analisis.domain.service;

import bo.phishshield.backend.analisis.domain.model.UrlAnalizada;

import java.util.Optional;
import java.util.Set;

/**
 * URL_ACORTADOR: la direccion es de un acortador (bit.ly, tinyurl.com...).
 *
 * Un enlace corto no es phishing por si mismo, por eso el peso es bajo. Pero
 * esconde el destino: PhishShield no sigue redirecciones (no visita sitios),
 * asi que solo puede avisar que no se ve a donde lleva.
 */
public class ReglaAcortador implements ReglaUrl {

    private static final Set<String> ACORTADORES = Set.of(
            "bit.ly", "bitly.com", "tinyurl.com", "cutt.ly", "t.co", "is.gd", "v.gd",
            "ow.ly", "goo.gl", "rebrand.ly", "shorturl.at", "rb.gy", "tiny.cc", "buff.ly",
            "s.id", "t.ly", "acortar.link", "lnkd.in", "shorte.st", "adf.ly", "bl.ink",
            "short.io", "tiny.one", "u.to", "clck.ru", "qrco.de"
    );

    @Override
    public String codigo() {
        return "URL_ACORTADOR";
    }

    @Override
    public Optional<String> evaluar(UrlAnalizada url) {
        String registrable = url.getDominioRegistrable();
        if (ACORTADORES.contains(registrable)) {
            return Optional.of("Es un enlace acortado (" + registrable
                    + "): no se puede ver a qué sitio lleva antes de abrirlo");
        }
        return Optional.empty();
    }
}

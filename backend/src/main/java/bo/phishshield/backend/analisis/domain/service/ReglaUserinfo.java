package bo.phishshield.backend.analisis.domain.service;

import bo.phishshield.backend.analisis.domain.model.UrlAnalizada;

import java.util.Optional;

/**
 * URL_USERINFO: hay una arroba antes del host.
 *
 * En https://bnb.com.bo@evil-site.com/login, lo que va antes de la @ es un
 * "usuario" que el navegador ignora: el sitio que se abre es evil-site.com.
 * Ningun sitio legitimo pide a sus clientes entrar asi; es un truco para que
 * la direccion empiece con el dominio del banco.
 */
public class ReglaUserinfo implements ReglaUrl {

    private static final int LARGO_MAXIMO_MOSTRADO = 60;

    @Override
    public String codigo() {
        return "URL_USERINFO";
    }

    @Override
    public Optional<String> evaluar(UrlAnalizada url) {
        if (url.getUserInfo() == null) {
            return Optional.empty();
        }
        String antes = url.getUserInfo();
        if (antes.length() > LARGO_MAXIMO_MOSTRADO) {
            antes = antes.substring(0, LARGO_MAXIMO_MOSTRADO) + "...";
        }
        return Optional.of("Hay una arroba antes del dominio: el navegador ignora '" + antes
                + "' y abre " + url.getHost());
    }
}

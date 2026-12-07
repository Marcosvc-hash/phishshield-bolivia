package bo.phishshield.backend.analisis.domain.service;

import bo.phishshield.backend.analisis.domain.model.DireccionIp;
import bo.phishshield.backend.analisis.domain.model.UrlAnalizada;

import java.util.Optional;

/**
 * URL_IP_LITERAL: un banco no publica su portal en una IP desnuda.
 *
 * Reconoce tambien las formas que esconden la IP: decimal (3232235777),
 * hexadecimal (0xc0a80101), octal (0300.0250.1.1) e IPv6 ([::1]).
 * Todas abren el mismo sitio que la IP de siempre.
 */
public class ReglaIpLiteral implements ReglaUrl {

    @Override
    public String codigo() {
        return "URL_IP_LITERAL";
    }

    @Override
    public Optional<String> evaluar(UrlAnalizada url) {
        return url.getDireccionIp().map(ip -> evidencia(url.getHost(), ip));
    }

    private static String evidencia(String host, DireccionIp ip) {
        return switch (ip.forma()) {
            case "IPv4" -> "La dirección usa la IP " + host + " en lugar de un dominio";
            case "IPv6" -> "La dirección usa la IP " + host + " (IPv6) en lugar de un dominio";
            default -> "La dirección esconde una IP escrita en forma " + ip.forma() + ": "
                    + host + " es " + ip.punteada();
        };
    }
}

package bo.phishshield.backend.analisis.domain.model;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Un host escrito como direccion IP, en cualquiera de las formas que acepta
 * un navegador. Los atacantes usan las raras para que no se note que es una IP:
 * http://3232235777/ y http://0xc0a80101/ abren lo mismo que http://192.168.1.1/.
 *
 * @param forma    como esta escrita: "IPv4", "decimal", "hexadecimal", "octal", "abreviada" o "IPv6"
 * @param punteada la IPv4 en la forma de siempre (192.168.1.1), o el host tal cual si es IPv6
 */
public record DireccionIp(String forma, String punteada) {

    private static final Pattern PARTE = Pattern.compile("0x[0-9a-f]*|[0-9]+");
    private static final Pattern IPV6 = Pattern.compile("^\\[[0-9a-f:.]+]$");

    /** El host ya va en minusculas, como lo deja UrlAnalizada. */
    public static Optional<DireccionIp> de(String host) {
        if (IPV6.matcher(host).matches()) {
            return Optional.of(new DireccionIp("IPv6", host));
        }
        String[] partes = host.split("\\.", -1);
        if (partes.length > 4) {
            return Optional.empty();
        }
        long[] valores = new long[partes.length];
        boolean hexadecimal = false;
        boolean octal = false;
        for (int i = 0; i < partes.length; i++) {
            String parte = partes[i];
            if (!PARTE.matcher(parte).matches()) {
                return Optional.empty();
            }
            Long valor;
            if (parte.startsWith("0x")) {
                hexadecimal = true;
                valor = numero(parte.substring(2), 16);
            } else if (parte.length() > 1 && parte.startsWith("0")) {
                octal = true;
                valor = numero(parte.substring(1), 8);
            } else {
                valor = numero(parte, 10);
            }
            if (valor == null) {
                return Optional.empty();
            }
            valores[i] = valor;
        }

        String forma;
        if (hexadecimal) {
            forma = "hexadecimal";
        } else if (octal) {
            forma = "octal";
        } else if (partes.length == 1) {
            forma = "decimal";
        } else if (partes.length == 4) {
            forma = "IPv4";
        } else {
            forma = "abreviada";
        }
        return Optional.of(new DireccionIp(forma, punteada(valores).orElse(host)));
    }

    /** Como inet_aton: la ultima parte llena los bytes que faltan (192.168.257 = 192.168.1.1). */
    private static Optional<String> punteada(long[] valores) {
        int n = valores.length;
        long total = 0;
        for (int i = 0; i < n - 1; i++) {
            if (valores[i] > 255) {
                return Optional.empty();
            }
            total = (total << 8) | valores[i];
        }
        int bytesUltima = 5 - n;
        long ultima = valores[n - 1];
        if (ultima >= (1L << (8 * bytesUltima))) {
            return Optional.empty();
        }
        total = (total << (8 * bytesUltima)) | ultima;
        return Optional.of(((total >> 24) & 255) + "." + ((total >> 16) & 255) + "."
                + ((total >> 8) & 255) + "." + (total & 255));
    }

    private static Long numero(String digitos, int base) {
        if (digitos.isEmpty()) {
            return 0L;
        }
        if (digitos.length() > 12) {
            return null;
        }
        try {
            return Long.parseLong(digitos, base);
        } catch (NumberFormatException e) {
            return null;   // por ejemplo "09" no es octal
        }
    }
}

package bo.phishshield.qa;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Ningun archivo dentro de un paquete domain/ (pruebas, auth y shared) puede
 * depender de frameworks: ni Spring, ni JPA, ni las herramientas de prueba
 * que usa la infraestructura (JUnit, Playwright, Rest Assured). Es la misma
 * regla que el docente revisa con git grep, comprobada en cada mvnw test.
 */
class DominioLimpioTest {

    private static final Path FUENTES = Path.of("src/main/java/bo/phishshield/qa");

    private static final Pattern IMPORT_PROHIBIDO = Pattern.compile(
            "^\\s*import\\s+(static\\s+)?(org\\.springframework|jakarta\\.persistence|org\\.junit"
                    + "|org\\.opentest4j|com\\.microsoft\\.playwright|io\\.restassured)\\b.*");

    @Test
    void ningun_archivo_de_un_dominio_importa_frameworks() throws IOException {
        assertTrue(Files.isDirectory(FUENTES), "No se encontró " + FUENTES.toAbsolutePath());

        List<Path> archivos;
        try (Stream<Path> recorrido = Files.walk(FUENTES)) {
            archivos = recorrido
                    .filter(p -> p.toString().endsWith(".java"))
                    .filter(p -> FUENTES.relativize(p).toString().replace('\\', '/').contains("/domain/"))
                    .toList();
        }

        List<String> violaciones = new ArrayList<>();
        for (Path archivo : archivos) {
            List<String> lineas = Files.readAllLines(archivo);
            for (int i = 0; i < lineas.size(); i++) {
                if (IMPORT_PROHIBIDO.matcher(lineas.get(i)).matches()) {
                    violaciones.add(FUENTES.relativize(archivo) + ":" + (i + 1) + "  " + lineas.get(i).strip());
                }
            }
        }

        assertTrue(archivos.size() > 30, "Se esperaban los dominios pruebas, auth y shared; se encontraron "
                + archivos.size() + " archivos");
        assertEquals(List.of(), violaciones);
    }
}
